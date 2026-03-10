package burp;

public class HistoryEntry {
    private long id;
    private long timestamp;
    private String toolSource;
    private String method;
    private String url;
    private String host;
    private int port;
    private boolean isHttps;
    private int statusCode;
    private String requestHeaders;
    private byte[] requestBody;
    private String responseHeaders;
    private byte[] responseBody;
    private String mimeType;
    private int contentLength;
    private String notes;

    public HistoryEntry() {}

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public String getToolSource() { return toolSource; }
    public void setToolSource(String toolSource) { this.toolSource = toolSource; }

    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }

    public boolean isHttps() { return isHttps; }
    public void setHttps(boolean https) { isHttps = https; }

    public int getStatusCode() { return statusCode; }
    public void setStatusCode(int statusCode) { this.statusCode = statusCode; }

    public String getRequestHeaders() { return requestHeaders; }
    public void setRequestHeaders(String requestHeaders) { this.requestHeaders = requestHeaders; }

    public byte[] getRequestBody() { return requestBody; }
    public void setRequestBody(byte[] requestBody) { this.requestBody = requestBody; }

    public String getResponseHeaders() { return responseHeaders; }
    public void setResponseHeaders(String responseHeaders) { this.responseHeaders = responseHeaders; }

    public byte[] getResponseBody() { return responseBody; }
    public void setResponseBody(byte[] responseBody) { this.responseBody = responseBody; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public int getContentLength() { return contentLength; }
    public void setContentLength(int contentLength) { this.contentLength = contentLength; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
