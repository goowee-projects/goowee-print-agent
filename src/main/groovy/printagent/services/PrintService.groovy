/*
 * Copyright 2026 the original author or authors.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package printagent.services

import com.profesorfalken.wmi4java.WMI4Java
import com.profesorfalken.wmi4java.WMIClass
import goowee.commons.utils.FileUtils
import goowee.commons.utils.LogUtils
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import printagent.config.AgentConfig
import printagent.domain.Print
import printagent.domain.PrintRequest
import printagent.domain.PrintResult
import printagent.domain.Printer

import javax.print.PrintServiceLookup
import java.nio.file.FileSystemException

@Slf4j
@Service
@CompileStatic
class PrintService {

    @Autowired
    AgentConfig agentConfig

    @Autowired
    PdfService pdfService

    @Autowired
    NiceLabelService niceLabelService

    @Autowired
    PrintSpoolClient printSpoolClient

    static List pageFormat = ['LANDSCAPE', 'PORTRAIT', 'REVERSE_LANDSCAPE']

    static String getDownloadUrl(String filename) {
        return "/printingQueue/downloadResource?pathname=print/${filename}"
    }

    PrintRequest getPrintRequest() {
        PrintRequest printRequest = printSpoolClient.getPrintRequest('/printingQueue/get')
        String message = printRequest.messageCode.toString() + ' - ' + printRequest.message
        if (printRequest.messageCode == 401) {
            throw new Exception(message)
        }

        if (printRequest.messageCode != 0) {
            log.info "Response message: " + message
        }

        if (printRequest.messageCode == 1) {
            printRequest = synchronizePrinters()
        }

        return printRequest
    }

    PrintRequest synchronizePrinters() {
        log.info "Synchronizing printers..."
        PrintRequest printerList = getPrinterList()
        PrintRequest printRequest = printSpoolClient.getPrintRequest('/printingQueue/get', printerList)
        if (printRequest.messageCode != 0) {
            log.info "Response message: " + printRequest.messageCode.toString() + ' - ' + printRequest.message
        }
        return printRequest
    }

    void printQueue(Printer printer) {
        log.info "Printer: " + printer.name + (printer.defaultPrinter ? " (DEFAULT)" : "") + (printer.width ? " - W"
                + printer.width : "") + (printer.height ? " - H" + printer.height : "") + (printer.orientation ? " - "
                + pageFormat[printer.orientation] : "")

        for (Print print in printer.queue) {
            try {
                attemptPrint(print, printer)
            } catch (Exception e) {
                log.error e.message
            }
        }
    }

    void attemptPrint(Print print, Printer printer) {
        try {
            downloadPrint(print)

            if (agentConfig.enablePrint) {
                executePrint(print, printer)

            } else {
                log.warn "Printing has been disabled, if you want to print please set 'enable-print: true' in your config file."
            }

            confirmPrint(print)

        } catch (Exception e) {
            log.error LogUtils.logStackTrace(e)
        }
    }

    private void downloadPrint(Print print) {
        String downloadUrl = getDownloadUrl(print.filename)
        log.info "Retrieving file #${print.id} - '${print.filename}' to '${agentConfig.spoolDirectory}'"
        byte[] arrayOfBytes = printSpoolClient.getBytes(downloadUrl)
        new File(agentConfig.spoolDirectory + print.filename).withOutputStream {
            it.write arrayOfBytes
        }
    }

    private void executePrint(Print print, Printer printer) {
        log.info "Printing #${print.id} '${print.filename}' to '${printer.name}' printer"
        switch (print.type) {
            case 'PDF':
                pdfService.print(print, printer)
                break

            case 'NICE_LABEL':
                niceLabelService.print(print, printer)
                break

            default:
                throw new Exception("Cannot print requests of type '${print.type}': Not implemented.")
        }
    }

    private void confirmPrint(Print print) {
        log.info "Done printing #${print.id}"

        PrintResult printResult = new PrintResult()
        printResult.id = print.id
        PrintRequest req = new PrintRequest()
        req.result = printResult
        PrintRequest printRequest = printSpoolClient.getPrintRequest('/printingQueue/get', req)
        log.trace printRequest.messageCode.toString() + ' - ' + printRequest.message

        try {
            if (agentConfig.enableDelete) {
                log.info "Deleting file #${print.id} - '${print.filename}'"
                FileUtils.deleteFile(agentConfig.spoolDirectory + print.filename)
            }
        } catch (FileSystemException ex) {
            log.error ex.message
        }
    }

    static PrintRequest getPrinterList() {
        PrintRequest printRequest = new PrintRequest()
        printRequest.messageCode = 2
        printRequest.message = "Synchronizing printers"
        printRequest.printers = []

        javax.print.PrintService[] printServices = PrintServiceLookup.lookupPrintServices(null, null)
        javax.print.PrintService defaultPrinter = PrintServiceLookup.lookupDefaultPrintService()
        log.info "Number of print services: " + printServices.length

        for (javax.print.PrintService printer : printServices) {
            Printer obj = new Printer()
            obj.name = printer.getName()
            if (printer.equals(defaultPrinter)) {
                obj.defaultPrinter = true
            } else {
                obj.defaultPrinter = false
            }

            printRequest.printers.add obj
        }

        if (false) {
            try {
                WMIClass wmiClass = WMIClass.WIN32_PRINTER
                WMI4Java printerProperties = WMI4Java.get().properties(['Name', 'WorkOffline'])
                List printerList = printerProperties.getWMIObjectList(wmiClass)

                for (Map printer in printerList) {
                    printRequest.printers.find { it.name = printer['Name'] }.online = (printer['WorkOffline'] == 'False')
                }

            } catch (Exception e) {
                log.warn "WMI4Java is not installed, online printer status will not be available."
            }
        }

        for (Printer printer in printRequest.printers) {
            log.info "Printer: " + printer.name + (printer.defaultPrinter ? " (DEFAULT)" : "") + (printer.online ? " - ONLINE" : " - OFFLINE")
        }

        return printRequest
    }
}
