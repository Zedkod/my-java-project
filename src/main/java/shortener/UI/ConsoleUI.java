package shortener.UI;

import shortener.core.ShortLink;
import shortener.core.LinkService;

import java.awt.Desktop;
import java.net.URI;
import java.util.List;
import java.util.Scanner;
import java.util.UUID;

/**
 * Консольный интерфейс. Пользователь идентифицируется по UUID,
 * который генерируется при старте (и может быть заменён командой use).
 */
public class ConsoleUI {

    private final LinkService service;
    private final Scanner scanner;
    private UUID currentUser;
    private boolean running = true;

    public ConsoleUI(LinkService service) {
        this.service = service;
        this.scanner = new Scanner(System.in);
        this.currentUser = UUID.randomUUID();
    }

    public void run() {
        System.out.println("=== Сервис сокращения ссылок ===");
        System.out.println("Ваш UUID: " + currentUser);
        System.out.println("Введите 'help' для списка команд\n");

        while (running) {
            System.out.print("> ");
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) continue;
            try {
                handleCommand(line);
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("Ошибка: " + e.getMessage());
            } catch (Exception e) {
                System.out.println("Неожиданная ошибка: " + e.getMessage());
            }
        }
    }

    private void handleCommand(String line) {
        String[] parts = line.split("\\s+", 3);
        String cmd = parts[0].toLowerCase();
        switch (cmd) {
            case "help"    -> printHelp();
            case "create"  -> handleCreate(parts);
            case "open"    -> handleOpen(parts);
            case "list"    -> handleList();
            case "edit"    -> handleEdit(parts);
            case "delete"  -> handleDelete(parts);
            case "whoami"  -> System.out.println("Ваш UUID: " + currentUser);
            case "use"     -> handleUse(parts);
            case "exit", "quit" -> running = false;
            default -> System.out.println("Неизвестная команда. Введите 'help'.");
        }
    }

    private void handleCreate(String[] parts) {
        if (parts.length < 2) {
            System.out.println("Использование: create <url> [maxClicks]");
            return;
        }
        String url = parts[1];
        Integer maxClicks = parts.length >= 3 ? parsePositiveInt(parts[2]) : null;

        ShortLink link = service.createLink(currentUser, url, maxClicks);
        System.out.println("Короткая ссылка: " + link.getCode());
        System.out.println("Оригинал:        " + link.getOriginalUrl());
        System.out.println("Лимит:          " + link.getMaxClicks());
        System.out.println("Действует до:   " + link.getExpiresAt());
    }

    private void handleOpen(String[] parts) {
        if (parts.length < 2) {
            System.out.println("Использование: open <code>");
            return;
        }
        ShortLink link = service.resolve(parts[1]); // бросит сообщение, если недоступна
        System.out.println("Переход по ссылке: " + link.getOriginalUrl());
        System.out.println("Осталось переходов: "
                + (link.getMaxClicks() - link.getCurrentClicks()));
        openInBrowser(link.getOriginalUrl());
    }

    private void handleList() {
        List<ShortLink> links = service.getUserLinks(currentUser);
        if (links.isEmpty()) {
            System.out.println("У вас ещё нет ссылок.");
            return;
        }
        System.out.println("Ваши ссылки:");
        for (ShortLink l : links) {
            String status = l.isExpired() ? "ИСТЁК"
                    : l.isLimitReached() ? "ЛИМИТ"
                    : "АКТИВНА";
            System.out.printf("  %s -> %s [%s] (%d/%d)%n",
                    l.getCode(), l.getOriginalUrl(), status,
                    l.getCurrentClicks(), l.getMaxClicks());
        }
    }

    private void handleEdit(String[] parts) {
        if (parts.length < 3) {
            System.out.println("Использование: edit <code> <maxClicks>");
            return;
        }
        ShortLink link = service.editMaxClicks(currentUser, parts[1], parsePositiveInt(parts[2]));
        System.out.println("Новый лимит: " + link.getMaxClicks());
    }

    private void handleDelete(String[] parts) {
        if (parts.length < 2) {
            System.out.println("Использование: delete <code>");
            return;
        }
        service.deleteLink(currentUser, parts[1]);
        System.out.println("Ссылка удалена.");
    }

    private void handleUse(String[] parts) {
        if (parts.length < 2) {
            System.out.println("Использование: use <uuid>");
            return;
        }
        try {
            currentUser = UUID.fromString(parts[1]);
            System.out.println("Текущий пользователь: " + currentUser);
        } catch (IllegalArgumentException e) {
            System.out.println("Некорректный UUID");
        }
    }

    private int parsePositiveInt(String s) {
        try {
            int n = Integer.parseInt(s);
            if (n <= 0) throw new IllegalArgumentException("Число должно быть положительным");
            return n;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Ожидалось число: " + s);
        }
    }

    private void openInBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                System.out.println("(Браузер недоступен. Скопируйте URL: " + url + ")");
            }
        } catch (Exception e) {
            System.out.println("Не удалось открыть браузер: " + e.getMessage());
        }
    }

    private void printHelp() {
        System.out.println("""
                Доступные команды:
                  create <url> [maxClicks]  - создать короткую ссылку
                  open <code>               - перейти по короткой ссылке
                  list                      - показать мои ссылки
                  edit <code> <maxClicks>   - изменить лимит переходов
                  delete <code>             - удалить ссылку
                  whoami                    - показать текущий UUID
                  use <uuid>                - переключиться на другого пользователя
                  help                      - эта справка
                  exit                      - выход
                """);
    }
}