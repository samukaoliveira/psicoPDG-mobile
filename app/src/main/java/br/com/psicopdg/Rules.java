package br.com.psicopdg;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class Rules {

    static final Locale BR = new Locale("pt", "BR");
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu", BR);

    static String date(String iso) {
        return iso.isEmpty() ? "—" : LocalDate.parse(iso.substring(0, 10)).format(DATE);
    }

    static String money(long cents) {
        return NumberFormat.getCurrencyInstance(BR).format(cents / 100.0);
    }

    static int price(String kind, String method) {
        if (kind.equals("PACOTE")) return method.equals("CARTAO") ? 31500 : 30000;
        return kind.equals("ANAMNESE") ? 9000 : 8000;
    }

    static String label(String s) {
        if (s.equals("CARTAO")) return "Cartão";
        return s.isEmpty() ? s : s.substring(0, 1) + s.substring(1).toLowerCase(BR);
    }
}
