package shortener;

import shortener.config.AppConfig;
import shortener.core.LinkService;
import shortener.core.CodeGenerator;
import shortener.infra.LinkRepository;
import shortener.UI.ConsoleUI;

public class Main {

    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.load("config.properties");

        LinkRepository repository = new LinkRepository();
        CodeGenerator generator = new CodeGenerator(config.getCodeLength());
        LinkService service = new LinkService(repository, generator, config);

        service.startCleanup();
        try {
            new ConsoleUI(service).run();
        } finally {
            service.stopCleanup();
        }
    }
}