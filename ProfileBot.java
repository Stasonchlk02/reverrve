package org.example;

import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.*;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class ProfileBot extends TelegramLongPollingBot {

    private final String BOT_TOKEN = "8827507215:AAGCzPvre3sPFu4wcfR80EMANm-gAgRONlQ";
    private final String BOT_USERNAME = "GetNumbers5152bot";
    private final long ADMIN_CHAT_ID = 1636373767L;

    private final List<PhoneRecord> phoneRecords = new ArrayList<>();

    // Храним состояние: какой номер выбран для отправки
    private String selectedPhoneForMessage = null;

    @Override
    public String getBotUsername() {
        return BOT_USERNAME;
    }

    @Override
    public String getBotToken() {
        return BOT_TOKEN;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (!update.hasMessage() && !update.hasCallbackQuery()) return;

        // Обработка нажатий на кнопки
        if (update.hasCallbackQuery()) {
            handleCallback(update);
            return;
        }

        Message message = update.getMessage();
        long chatId = message.getChatId();

        // Только админ может управлять
        if (chatId != ADMIN_CHAT_ID) {
            sendMessage(chatId, "❌ У вас нет доступа к этому боту.");
            return;
        }

        // Команды админа
        if (message.hasText()) {
            String text = message.getText();

            if (text.equals("/start")) {
                sendMessage(chatId, "✅ Бот готов. Отправляйте PDF-файлы с профилями.\n\nКоманды:\n/numbers - список номеров\n/send - отправить сообщение выбранному номеру из PDF\n/sendmanual - отправить сообщение на любой номер");

            } else if (text.equals("/numbers")) {
                sendNumbersList(chatId);

            } else if (text.equals("/send")) {
                showNumberSelection(chatId);

            } else if (text.equals("/sendmanual")) {
                sendMessage(chatId, "✏️ Введите номер телефона в формате +79XXXXXXXXX и текст сообщения через пробел.\n\nПример: +79123456789 Привет, это тестовое сообщение");
                selectedPhoneForMessage = "MANUAL_MODE"; // Специальный флаг для ручного ввода

            } else if (selectedPhoneForMessage != null && !text.isEmpty()) {
                if (selectedPhoneForMessage.equals("MANUAL_MODE")) {
                    // Ручной ввод номера и сообщения
                    sendManualSms(chatId, text);
                    selectedPhoneForMessage = null;
                } else {
                    // Отправляем сообщение на выбранный номер из списка
                    sendSmsToSelectedNumber(chatId, text);
                    selectedPhoneForMessage = null;
                }
            }
        }

        // Обработка PDF файлов
        if (message.hasDocument() && message.getDocument().getMimeType().equals("application/pdf")) {
            processPdfFile(message);
        }
    }

    // Обработка нажатий на кнопки
    private void handleCallback(Update update) {
        String callbackData = update.getCallbackQuery().getData();
        long chatId = update.getCallbackQuery().getMessage().getChatId();

        if (callbackData.startsWith("send_")) {
            // Выбран номер для отправки
            String phone = callbackData.substring(5);
            selectedPhoneForMessage = phone;

            sendMessage(chatId, "✏️ Введите текст сообщения для отправки на номер " + phone + ":");
        }
    }

    // Показать список номеров для выбора
    private void showNumberSelection(long chatId) {
        if (phoneRecords.isEmpty()) {
            sendMessage(chatId, "❌ Список номеров пуст. Сначала отправьте PDF.");
            return;
        }

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        for (PhoneRecord record : phoneRecords) {
            InlineKeyboardButton button = new InlineKeyboardButton();
            button.setText(record.getPhone()); // Текст на кнопке
            button.setCallbackData("send_" + record.getPhone()); // Данные при нажатии

            List<InlineKeyboardButton> row = new ArrayList<>();
            row.add(button);
            rows.add(row);
        }

        markup.setKeyboard(rows);

        SendMessage message = new SendMessage();
        message.setChatId(chatId);
        message.setText("📱 Выберите номер для отправки сообщения:");
        message.setReplyMarkup(markup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    // Отправить SMS на выбранный номер из PDF
    private void sendSmsToSelectedNumber(long chatId, String messageText) {
        if (selectedPhoneForMessage == null) {
            sendMessage(chatId, "❌ Ошибка: номер не выбран.");
            return;
        }

        WhatsAppSender sender = new WhatsAppSender();
        boolean success = sender.sendMessage(selectedPhoneForMessage, messageText);

        if (success) {
            sendMessage(chatId, "✅ Сообщение отправлено в WhatsApp на " + selectedPhoneForMessage);
        } else {
            sendMessage(chatId, "❌ Ошибка отправки в WhatsApp на " + selectedPhoneForMessage +
                    "\n\nВозможные причины:\n- У получателя нет WhatsApp\n- Неверный номер\n- Бот не подключён к WhatsApp");
        }
    }

    // Отправить SMS на вручную введенный номер
    private void sendManualSms(long chatId, String userInput) {
        int firstSpace = userInput.indexOf(' ');
        if (firstSpace == -1) {
            sendMessage(chatId, "❌ Неверный формат. Используйте: +79XXXXXXXXX Текст");
            return;
        }

        String phone = userInput.substring(0, firstSpace).trim();
        String message = userInput.substring(firstSpace + 1).trim();

        if (!phone.matches("\\+7\\d{10}")) {
            sendMessage(chatId, "❌ Неверный формат номера. Используйте +79XXXXXXXXX");
            return;
        }

        if (message.isEmpty()) {
            sendMessage(chatId, "❌ Текст сообщения не может быть пустым");
            return;
        }

        sendMessage(chatId, "⏳ Отправка WhatsApp на " + phone + "...");

        WhatsAppSender sender = new WhatsAppSender();
        boolean success = sender.sendMessage(phone, message);

        if (success) {
            sendMessage(chatId, "✅ Сообщение успешно отправлено в WhatsApp на " + phone);
        } else {
            sendMessage(chatId, "❌ Ошибка отправки WhatsApp на " + phone);
        }
    }

    private void processPdfFile(Message message) {
        Document document = message.getDocument();
        String fileName = document.getFileName();

        try {
            File file = downloadFile(document);
            List<String> phones = PdfPhoneExtractor.extractPhones(file);

            if (phones.isEmpty()) {
                sendMessage(message.getChatId(), "⚠️ В PDF не найдено номеров телефона.");
            } else {
                // Убираем АВТОМАТИЧЕСКУЮ отправку SMS
                for (String phone : phones) {
                    PhoneRecord record = new PhoneRecord(
                            phone,
                            fileName,
                            message.getFrom().getUserName(),
                            message.getFrom().getFirstName()
                    );
                    phoneRecords.add(record);
                    System.out.println("✅ Найден номер: " + phone);
                    // НЕ ОТПРАВЛЯЕМ SMS АВТОМАТИЧЕСКИ!
                }

                sendMessage(message.getChatId(),
                        String.format("✅ Успешно извлечено %d номеров из файла %s.\n\nИспользуйте /send для отправки сообщений выбранному номеру.",
                                phones.size(), fileName));
            }
            file.delete();

        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(message.getChatId(), "❌ Ошибка при обработке PDF: " + e.getMessage());
        }
    }

    private java.io.File downloadFile(Document document) throws TelegramApiException {
        GetFile getFile = new GetFile();
        getFile.setFileId(document.getFileId());
        org.telegram.telegrambots.meta.api.objects.File fileObj = execute(getFile);
        return downloadFile(fileObj);
    }

    private void sendNumbersList(long chatId) {
        if (phoneRecords.isEmpty()) {
            sendMessage(chatId, "Список номеров пока пуст.");
            return;
        }
        StringBuilder sb = new StringBuilder("📋 Список всех номеров:\n\n");
        for (int i = 0; i < phoneRecords.size(); i++) {
            sb.append(i + 1).append(". ").append(phoneRecords.get(i).getPhone()).append("\n");
        }
        sendMessage(chatId, sb.toString());
    }

    private void sendMessage(long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId);
        message.setText(text);
        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}