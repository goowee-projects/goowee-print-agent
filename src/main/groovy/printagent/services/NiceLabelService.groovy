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

import goowee.commons.utils.ExportUtils
import goowee.commons.utils.FileUtils
import goowee.commons.utils.ImportUtils
import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import printagent.config.AgentConfig
import printagent.config.NiceLabelConfig
import printagent.domain.Print
import printagent.domain.Printer

@Slf4j
@Service
@CompileStatic
class NiceLabelService {

    @Autowired
    AgentConfig agentConfig

    @Autowired
    NiceLabelConfig niceLabelConfig

    void print(Print print, Printer printer) {
        log.info "Printing NICE LABEL document..."

        String inputFilename = agentConfig.spoolDirectory + print.filename
        List<String> columns = ImportUtils.columnsFromCsv(inputFilename)

        List<Map> commands = []
        ImportUtils.fromCsv(inputFilename, columns, [quote: '']) { Map record ->
            commands.add(record)
        }

        String outputFilename = niceLabelConfig.workDirectory + 'nice-label-print-data.csv'
        List niceLabelColumns = ['@Label', '@Printer', '@Quantity']

        ExportUtils.toCsv(outputFilename, commands, niceLabelColumns + columns, [:]) { record ->
            record['@Label'] = niceLabelConfig.labelsDirectory + print.template
            record['@Printer'] = printer.name
            record['@Quantity'] = print.quantity
        }

        log.info "Updating last modified time to '${niceLabelConfig.workDirectory + niceLabelConfig.triggerFilename}'"
        FileUtils.touch(niceLabelConfig.workDirectory + niceLabelConfig.triggerFilename)

        log.info "Waiting ${niceLabelConfig.waitPrintingSec}s for Nice Label to complete printing"
        sleep(niceLabelConfig.waitPrintingSec * 1000)
    }

}
