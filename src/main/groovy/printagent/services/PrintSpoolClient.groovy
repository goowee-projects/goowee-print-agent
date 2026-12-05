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

import goowee.commons.http.client.HttpClient
import goowee.commons.http.client.HttpRequest
import goowee.commons.http.client.HttpResponse
import goowee.commons.http.client.HttpResponseType
import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import jakarta.annotation.PostConstruct
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import printagent.config.AgentConfig
import printagent.config.ServerConfig
import printagent.domain.PrintRequest

@Service
@CompileStatic
class PrintSpoolClient {

    @Autowired
    AgentConfig agentConfig

    @Autowired
    ServerConfig serverConfig

    private CloseableHttpClient httpClient

    private String joinUrl(String path) {
        String baseUrl = serverConfig.url.replaceAll('/+$', '')
        String relativePath = path.replaceAll('^/+', '')
        return "${baseUrl}/${relativePath}"
    }

    private String responseDetail(HttpResponse response) {
        String detail = response.body instanceof String ? (response.body as String).trim() : response.message
        if (!detail) {
            return 'no response details'
        }
        return detail.length() > 200 ? detail.substring(0, 200) : detail
    }

    @PostConstruct
    void init() {
        httpClient = HttpClient.create(30, serverConfig.forceValidSslCertificate)
    }

    void setDefaultHeaders(HttpRequest request) {
        request.header('User-Agent', 'Goowee Printer Agent')
        request.header('Auth-Token', agentConfig.apiKey)
    }

    /**
     * Makes an HTTP POST request to the given URL with optional body and headers,
     * and parses the response as a PrintRequest.
     */
    @CompileDynamic
    PrintRequest getPrintRequest(String url, PrintRequest body = null) {
        String finalUrl = joinUrl(url)

        if (body == null) {
            body = new PrintRequest()
        }

        HttpRequest request = HttpRequest.POST(finalUrl)
        setDefaultHeaders(request)
        request.body(body)

        HttpResponse response = HttpClient.call(httpClient, request)
        if (!response.ok) {
            throw new IllegalStateException("Server returned HTTP ${response.status} for '${finalUrl}': ${responseDetail(response)}")
        }
        if (!(response.body instanceof Map)) {
            String bodyType = response.body == null ? 'null' : response.body.getClass().simpleName
            throw new IllegalStateException("Expected a JSON object from '${finalUrl}', received ${bodyType}: ${responseDetail(response)}")
        }
        return new PrintRequest(response.body as Map)
    }

    /**
     * Makes an HTTP GET request and returns the raw bytes.
     */
    byte[] getBytes(String url) {
        String finalUrl = joinUrl(url)

        def request = HttpRequest.GET(finalUrl)
        setDefaultHeaders(request)

        HttpResponse response = HttpClient.download(httpClient, request)
        return response.body as byte[]
    }

    /**
     * Makes an HTTP GET request and returns the response as String.
     */
    String getString(String url, Map<String, String> headers = [:]) {
        String finalUrl = joinUrl(url)

        def request = HttpRequest.GET(finalUrl)
        setDefaultHeaders(request)

        HttpResponse response = HttpClient.call(httpClient, request, HttpResponseType.RAW)
        return response.body as String
    }
}
