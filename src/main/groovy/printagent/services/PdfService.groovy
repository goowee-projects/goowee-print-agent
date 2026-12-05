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

import goowee.commons.utils.PDFBoxUtils
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.printing.PDFPrintable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import printagent.config.AgentConfig
import printagent.domain.Print
import printagent.domain.Printer

import javax.print.PrintService
import javax.print.PrintServiceLookup
import java.awt.print.Book
import java.awt.print.PageFormat
import java.awt.print.Paper
import java.awt.print.PrinterJob

@Slf4j
@Service
@CompileStatic
class PdfService {

    @Autowired
    AgentConfig agentConfig

    void print(Print print, Printer printer) {
        log.info "Printing PDF document..."

        PDDocument document = PDDocument.load(new File(agentConfig.spoolDirectory + print.filename))
        PrintService printService = findPrintService(printer.name)
        if (!printService) {
            log.warn "Printer '${printer.name}' doesn't exist."
            document.close()
            return
        }

        Float width = printer.width ?: 210
        Float height = printer.height ?: 297
        Float leftMargin = printer.leftMargin ?: 0
        Float topMargin = printer.topMargin ?: 0
        Integer orientation = printer.orientation ?: PageFormat.PORTRAIT

        Paper paper = new Paper()
        paper.setSize(PDFBoxUtils.mmToPt(width), PDFBoxUtils.mmToPt(height))
        paper.setImageableArea(PDFBoxUtils.mmToPt(leftMargin), PDFBoxUtils.mmToPt(topMargin), paper.getWidth(), paper.getHeight())
        PageFormat pageFormat = new PageFormat()
        pageFormat.setPaper(paper)
        pageFormat.setOrientation(orientation)

        Book book = new Book()
        book.append(new PDFPrintable(document), pageFormat, document.getNumberOfPages())

        PrinterJob job = PrinterJob.getPrinterJob()
        job.setPrintService(printService)
        job.setPageable(book)
//        job.setPrintable(new PDFPrintable(document), pageFormat)
//        job.setPageable(new PDFPageable(document))
        job.print()
        document.close()
    }

    private static PrintService findPrintService(String printerName) {
        PrintService[] printServices = PrintServiceLookup.lookupPrintServices(null, null)
        for (PrintService printService in printServices) {
            if (printService.getName().trim() == printerName) {
                return printService
            }
        }
        return null
    }
}
