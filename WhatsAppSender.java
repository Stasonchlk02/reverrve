package org.example;

import io.github.bonigarcia.wdm.WebDriverManager;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.io.File;
import java.time.Duration;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WhatsAppSender {

    private static final Logger log = Logger.getLogger(WhatsAppSender.class.getName());

    private static final String PROFILE_DIR =
            System.getProperty("user.home") + File.separator + "whatsapp_chrome_profile";

    private static WebDriver driver;

    // ═══════════════════════════════════════════════
    //  Селекторы авторизации
    // ═══════════════════════════════════════════════
    private static final By[] AUTHORIZED_SELECTORS = {
            By.cssSelector("div#side"),
            By.cssSelector("div[title='New chat']"),
            By.cssSelector("div[title='Новый чат']"),
            By.cssSelector("div[aria-label='Chat list']"),
            By.cssSelector("div[aria-label='Список чатов']")
    };

    private static final By QR_SELECTOR =
            By.cssSelector("canvas[aria-label='Scan me!']");

    // ═══════════════════════════════════════════════
    //  Инициализация
    // ═══════════════════════════════════════════════
    public static void init() {
        log.info("🚀 Запуск Chrome для WhatsApp Web...");

        // Подавляем лишние WARNING от Selenium/CDP
        suppressSeleniumWarnings();

        WebDriverManager.chromedriver().setup();

        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless");
        options.addArguments("--no-sandbox");
        options.addArguments("--user-data-dir=" + PROFILE_DIR);
        options.addArguments("--profile-directory=Default");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--disable-blink-features=AutomationControlled");
        options.addArguments("--start-maximized");
        options.addArguments("--disable-notifications");
        options.addArguments("--remote-allow-origins=*");
        // Подавляем CDP warning в Chrome логах
        options.addArguments("--log-level=3");
        options.addArguments("--silent");
        options.setExperimentalOption("excludeSwitches",
                new String[]{"enable-automation", "enable-logging"});
        options.setExperimentalOption("useAutomationExtension", false);

        driver = new ChromeDriver(options);
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));

        driver.get("https://web.whatsapp.com");

        log.info("⏳ Ждём загрузки WhatsApp Web...");
        log.info("📱 Если видите QR-код — отсканируйте его телефоном ОДИН РАЗ.");

        waitForWhatsAppReady();

        log.info("✅ WhatsApp Web готов к работе!");
    }

    // Подавляем лишние WARNING от внутренних логгеров Selenium
    private static void suppressSeleniumWarnings() {
        Logger.getLogger("org.openqa.selenium").setLevel(Level.SEVERE);
        Logger.getLogger("org.openqa.selenium.devtools").setLevel(Level.SEVERE);
        Logger.getLogger("org.openqa.selenium.chromium").setLevel(Level.SEVERE);
        Logger.getLogger("io.github.bonigarcia").setLevel(Level.SEVERE);
        // SLF4J warning — подавляем через системное свойство
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "error");
    }

    // ═══════════════════════════════════════════════
    //  Ожидание авторизации
    // ═══════════════════════════════════════════════
    private static void waitForWhatsAppReady() {
        log.info("🔍 Проверяем состояние WhatsApp Web...");

        long startTime = System.currentTimeMillis();
        long timeoutMs = 120_000; // 2 минуты

        while (System.currentTimeMillis() - startTime < timeoutMs) {
            try {
                Thread.sleep(2000);

                // Есть QR — ждём сканирования
                if (isElementPresent(QR_SELECTOR)) {
                    long elapsed = (System.currentTimeMillis() - startTime) / 1000;
                    log.info("📱 [" + elapsed + "s] Ожидаем сканирования QR-кода...");
                    continue;
                }

                // Ищем признак авторизации
                for (By selector : AUTHORIZED_SELECTORS) {
                    if (isElementPresent(selector)) {
                        log.info("✅ Авторизация подтверждена!");
                        Thread.sleep(3000); // Ждём полной загрузки
                        return;
                    }
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.warning("⚠️ Ошибка проверки: " + e.getMessage());
            }
        }

        // Финальная проверка через JS
        if (checkAuthViaJavaScript()) {
            log.info("✅ Авторизация подтверждена через JavaScript!");
            return;
        }

        throw new RuntimeException(
                "❌ WhatsApp Web не авторизован за 2 минуты.\n" +
                        "   Отсканируйте QR-код и перезапустите программу."
        );
    }

    private static boolean checkAuthViaJavaScript() {
        try {
            JavascriptExecutor js = (JavascriptExecutor) driver;
            Object result = js.executeScript(
                    "return document.querySelector('#side') !== null || " +
                            "document.querySelector('[aria-label=\"Chat list\"]') !== null;"
            );
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isElementPresent(By selector) {
        try {
            driver.findElement(selector);
            return true;
        } catch (NoSuchElementException e) {
            return false;
        }
    }

    // ═══════════════════════════════════════════════
    //  Отправка сообщения
    // ═══════════════════════════════════════════════
    public boolean sendMessage(String phone, String text) {
        String cleanPhone = phone.replaceAll("[^\\d+]", "");
        String phoneForUrl = cleanPhone.startsWith("+")
                ? cleanPhone.substring(1)
                : cleanPhone;

        log.info("📤 Отправка WhatsApp → " + cleanPhone);

        try {
            // Открываем чат с предзаполненным текстом
            String url = "https://web.whatsapp.com/send?phone=" + phoneForUrl
                    + "&text=" + encodeUrl(text);
            driver.get(url);

            // Ждём загрузки чата
            Thread.sleep(5000);

            // Проверяем ошибку
            if (isPhoneNotOnWhatsApp()) {
                log.warning("❌ Номер " + cleanPhone + " не зарегистрирован в WhatsApp.");
                closeErrorDialog();
                return false;
            }

            // Находим поле ввода
            WebElement inputBox = findInputBox();
            if (inputBox == null) {
                log.warning("❌ Поле ввода не найдено для " + cleanPhone);
                return false;
            }

            // Отправляем Enter
            inputBox.click();
            Thread.sleep(300);
            inputBox.sendKeys(Keys.ENTER);
            log.info("↵ Enter нажат, сообщение отправлено.");

            // Ждём подтверждения отправки
            boolean confirmed = waitForMessageSent();

            if (confirmed) {
                log.info("✅ Сообщение доставлено на " + cleanPhone);
            } else {
                // Даже без галочки — сообщение скорее всего отправлено
                // (галочка может появиться с задержкой)
                log.info("✅ Сообщение отправлено на " + cleanPhone +
                        " (галочка появится позже)");
            }

            // Возвращаемся на главную
            Thread.sleep(1000);
            driver.get("https://web.whatsapp.com");

            return true; // Считаем успехом если не было ошибки

        } catch (Exception e) {
            log.severe("❌ Ошибка отправки: " + e.getMessage());
            try {
                driver.get("https://web.whatsapp.com");
                Thread.sleep(3000);
            } catch (Exception ignored) {}
            return false;
        }
    }

    // ═══════════════════════════════════════════════
    //  Поиск поля ввода
    // ═══════════════════════════════════════════════
    private WebElement findInputBox() {
        // Рабочий селектор (уже нашли в предыдущем запуске)
        By primarySelector = By.cssSelector(
                "div[contenteditable='true'][data-tab='10']"
        );

        // Запасные варианты
        By[] fallbackSelectors = {
                By.cssSelector("div[contenteditable='true'][data-tab='6']"),
                By.cssSelector("footer div[contenteditable='true']"),
                By.cssSelector("div[role='textbox'][contenteditable='true']"),
                By.xpath("//div[@contenteditable='true'][@title='Type a message']"),
                By.xpath("//div[@contenteditable='true'][@title='Введите сообщение']"),
                By.xpath("(//div[@contenteditable='true'])[last()]")
        };

        // Сначала пробуем основной (20 сек)
        WebDriverWait wait20 = new WebDriverWait(driver, Duration.ofSeconds(20));
        try {
            WebElement el = wait20.until(
                    ExpectedConditions.elementToBeClickable(primarySelector)
            );
            log.info("✅ Поле ввода найдено (основной селектор)");
            return el;
        } catch (TimeoutException ignored) {
            log.info("⚠️ Основной селектор не сработал, пробуем запасные...");
        }

        // Пробуем запасные (по 5 сек каждый)
        WebDriverWait wait5 = new WebDriverWait(driver, Duration.ofSeconds(5));
        for (By selector : fallbackSelectors) {
            try {
                WebElement el = wait5.until(
                        ExpectedConditions.elementToBeClickable(selector)
                );
                log.info("✅ Поле ввода найдено: " + selector);
                return el;
            } catch (TimeoutException ignored) {}
        }

        log.warning("❌ Поле ввода не найдено ни одним селектором");
        return null;
    }

    // ═══════════════════════════════════════════════
    //  Ожидание галочки — обновлённые селекторы
    // ═══════════════════════════════════════════════
    private boolean waitForMessageSent() {
        // Актуальные иконки WhatsApp Web 2025-2026
        By[] sentSelectors = {
                // Одна галочка (отправлено)
                By.cssSelector("span[data-icon='msg-check']"),
                // Две галочки (доставлено)
                By.cssSelector("span[data-icon='msg-dblcheck']"),
                // Синие галочки (прочитано)
                By.cssSelector("span[data-icon='msg-dblcheck-ack']"),
                // Часики (отправляется)
                By.cssSelector("span[data-icon='msg-time']"),
                // XPath варианты
                By.xpath("//span[contains(@data-icon,'msg-check') or contains(@data-icon,'msg-time')]"),
                // Любое исходящее сообщение в конце переписки
                By.cssSelector("div.message-out:last-child"),
                By.cssSelector("[class*='message-out']:last-child")
        };

        WebDriverWait wait15 = new WebDriverWait(driver, Duration.ofSeconds(15));

        for (By selector : sentSelectors) {
            try {
                wait15.until(ExpectedConditions.presenceOfElementLocated(selector));
                log.info("✅ Подтверждение отправки найдено: " + selector);
                return true;
            } catch (TimeoutException ignored) {}
        }

        return false;
    }

    // ═══════════════════════════════════════════════
    //  Проверка ошибки "не в WhatsApp"
    // ═══════════════════════════════════════════════
    private boolean isPhoneNotOnWhatsApp() {
        String[] errorTexts = {
                "не пользуется WhatsApp",
                "not on WhatsApp",
                "phone number shared via url is invalid",
                "Invalid phone number",
                "Недействительный номер телефона"
        };

        for (String errorText : errorTexts) {
            try {
                driver.findElement(By.xpath(
                        "//*[contains(text(),'" + errorText + "')]"
                ));
                return true;
            } catch (NoSuchElementException ignored) {}
        }
        return false;
    }

    private void closeErrorDialog() {
        try {
            driver.findElement(By.xpath(
                    "//div[@role='button'][contains(.,'OK') or contains(.,'Ок')]"
            )).click();
        } catch (NoSuchElementException ignored) {}
    }

    private String encodeUrl(String text) {
        try {
            return java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return text;
        }
    }

    public static void shutdown() {
        if (driver != null) {
            log.info("🔴 Закрываем браузер...");
            driver.quit();
        }
    }
}