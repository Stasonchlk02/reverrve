package org.example;

import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

public class Main {
    public static void main(String[] args) {
        // Хук — при остановке программы закроем браузер
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("🔴 Завершение работы...");
            WhatsAppSender.shutdown();
        }));

        try {
            // 1. Запускаем Chrome + WhatsApp Web
            //    При первом запуске откроется браузер с QR-кодом
            //    Отсканируйте его телефоном — после этого сессия сохранится
            WhatsAppSender.init();

            // 2. Запускаем Telegram-бота
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
            botsApi.registerBot(new ProfileBot());

            System.out.println("✅ Всё запущено! Бот и WhatsApp Web работают.");

        } catch (Exception e) {
            System.err.println("❌ Ошибка запуска: " + e.getMessage());
            e.printStackTrace();
            WhatsAppSender.shutdown();
        }
    }
}