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

package printagent.application

import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Component
import printagent.config.AgentConfig
import printagent.config.ServerConfig
import printagent.domain.PrintRequest
import printagent.domain.Printer
import printagent.services.PrintService

@Slf4j
@Component
@CompileStatic
class Main {

    @Autowired
    AgentConfig agentConfig

    @Autowired
    ServerConfig serverConfig

    @Autowired
    PrintService printService

    void run() {
        log.info "Polling on server '${serverConfig.url}'"
        while (true) {
            checkForPrinting()
            sleep(serverConfig.pollingFrequencySec * 1000)
        }
    }

    void checkForPrinting() {
        PrintRequest printRequest
        try {
            printRequest = printService.getPrintRequest()

        } catch (Exception e) {
            log.warn "${e.message ?: e.cause.message} (waiting ${serverConfig.onErrorWaitSec}s before retrying...)"
            sleep(serverConfig.onErrorWaitSec * 1000)
        }

        if (!(printRequest && (printRequest.printers || printRequest.result))) {
            return
        }

        if (!serverConfig.useThreads) {
            for (printer in printRequest.printers) {
                printService.printQueue(printer)
            }
            return
        }

        List<Thread> threadList = []
        for (Printer printer in printRequest.printers) {
            Thread thread = Thread.start {
                printService.printQueue(printer)
            }
            threadList.add(thread)
        }

        threadList.each {
            it.join()
        }
    }
}
