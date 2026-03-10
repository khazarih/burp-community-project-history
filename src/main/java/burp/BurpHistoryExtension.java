package burp;

import burp.api.montoya.BurpExtension;
import burp.api.montoya.MontoyaApi;
import burp.api.montoya.extension.ExtensionUnloadingHandler;
import burp.api.montoya.logging.Logging;

public class BurpHistoryExtension implements BurpExtension {

    @Override
    public void initialize(MontoyaApi api) {
        Logging logging = api.logging();
        api.extension().setName("History DB");

        try {
            HistoryTab tab = new HistoryTab(api);
            HttpLogger logger = new HttpLogger(api, tab);

            api.http().registerHttpHandler(logger);
            api.userInterface().registerSuiteTab("History DB", tab);

            api.extension().registerUnloadingHandler(new ExtensionUnloadingHandler() {
                @Override
                public void extensionUnloaded() {
                    tab.closeProject();
                }
            });

            logging.logToOutput("History DB extension loaded. Select or create a project to start logging.");

        } catch (Exception e) {
            logging.logToError("Failed to initialize History DB: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }
}
