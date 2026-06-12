package org.example;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PdfPhoneExtractor {

    // Ищем шаблон с цифрами, похожий на номер телефона
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(\\+7|8|7)[\\s\\u00A0\\-\\(\\)]*\\d[\\s\\u00A0\\-\\(\\)]*\\d[\\s\\u00A0\\-\\(\\)]*\\d[\\s\\u00A0\\-\\(\\)]*\\d[\\s\\u00A0\\-\\(\\)]*\\d[\\s\\u00A0\\-\\(\\)]*\\d[\\s\\u00A0\\-\\(\\)]*\\d[\\s\\u00A0\\-\\(\\)]*\\d[\\s\\u00A0\\-\\(\\)]*\\d[\\s\\u00A0\\-\\(\\)]*\\d"
    );

    public static List<String> extractPhones(File pdfFile) throws IOException {
        List<String> phones = new ArrayList<>();

        try (PDDocument document = Loader.loadPDF(pdfFile)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);

            Matcher matcher = PHONE_PATTERN.matcher(text);

            while (matcher.find()) {
                String found = matcher.group();
                // Оставляем только цифры и + в начале
                String cleaned = found.replaceAll("[^\\d+]", "");

                // Приводим к формату +7XXXXXXXXXX
                String phone;
                if (cleaned.startsWith("+7")) {
                    phone = cleaned.substring(0, 12);
                } else if (cleaned.startsWith("8")) {
                    phone = "+7" + cleaned.substring(1);
                } else if (cleaned.startsWith("7")) {
                    phone = "+7" + cleaned.substring(1);
                } else {
                    phone = "+7" + cleaned;
                }

                if (phone.matches("\\+7\\d{10}") && !phones.contains(phone)) {
                    phones.add(phone);
                }
            }
        }
        return phones;
    }
}