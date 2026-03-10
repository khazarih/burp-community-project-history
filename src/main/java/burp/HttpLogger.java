package burp;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.handler.*;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import burp.api.montoya.logging.Logging;

public class HttpLogger implements HttpHandler {

    private final HistoryTab tab;
    private final Logging logging;

    public HttpLogger(MontoyaApi api, HistoryTab tab) {
        this.tab = tab;
        this.logging = api.logging();
    }

    @Override
    public RequestToBeSentAction handleHttpRequestToBeSent(HttpRequestToBeSent requestToBeSent) {
        return RequestToBeSentAction.continueWith(requestToBeSent);
    }

    @Override
    public ResponseReceivedAction handleHttpResponseReceived(HttpResponseReceived responseReceived) {
        HistoryDatabase db = tab.getDatabase();
        if (db == null) {
            return ResponseReceivedAction.continueWith(responseReceived);
        }

        try {
            HttpRequest request = responseReceived.initiatingRequest();
            HttpResponse response = responseReceived;

            HistoryEntry entry = new HistoryEntry();
            entry.setTimestamp(System.currentTimeMillis());
            entry.setToolSource(responseReceived.toolSource().toolType().toolName());
            entry.setMethod(request.method());
            entry.setUrl(request.url());
            entry.setHost(request.httpService().host());
            entry.setPort(request.httpService().port());
            entry.setHttps(request.httpService().secure());

            entry.setStatusCode(response.statusCode());

            StringBuilder reqHeaders = new StringBuilder();
            reqHeaders.append(request.method()).append(" ").append(request.path()).append(" ").append(request.httpVersion()).append("\r\n");
            request.headers().forEach(h -> reqHeaders.append(h.name()).append(": ").append(h.value()).append("\r\n"));
            entry.setRequestHeaders(reqHeaders.toString());
            entry.setRequestBody(request.body().getBytes());

            StringBuilder respHeaders = new StringBuilder();
            respHeaders.append(response.httpVersion()).append(" ").append(response.statusCode()).append(" ").append(response.reasonPhrase()).append("\r\n");
            response.headers().forEach(h -> respHeaders.append(h.name()).append(": ").append(h.value()).append("\r\n"));
            entry.setResponseHeaders(respHeaders.toString());
            entry.setResponseBody(response.body().getBytes());

            String mimeType = response.statedMimeType().description();
            entry.setMimeType(mimeType);
            entry.setContentLength(response.body().length());

            long id = db.insert(entry);
            entry.setId(id);

            javax.swing.SwingUtilities.invokeLater(() -> tab.addEntry(entry));

        } catch (Exception e) {
            logging.logToError("Failed to log HTTP entry: " + e.getMessage());
        }

        return ResponseReceivedAction.continueWith(responseReceived);
    }
}
