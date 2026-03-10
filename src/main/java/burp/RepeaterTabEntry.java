package burp;

public class RepeaterTabEntry {
    private long id;
    private String name;
    private String host;
    private int port;
    private boolean isHttps;
    private String request;

    public RepeaterTabEntry() {}

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }

    public boolean isHttps() { return isHttps; }
    public void setHttps(boolean https) { isHttps = https; }

    public String getRequest() { return request; }
    public void setRequest(String request) { this.request = request; }
}
