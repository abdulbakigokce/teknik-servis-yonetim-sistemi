package teknikservis.sayfa;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Formlarda ortak kullanılan denetimler. Hata varsa mesajı listeye ekler. */
final class Denetim {
    private Denetim() { }

    static void zorunlu(List<String> hatalar, String deger, String alan, int enUzun) {
        if (deger == null || deger.isBlank()) hatalar.add(alan + " zorunludur.");
        else uzunluk(hatalar, deger, alan, enUzun);
    }

    static void uzunluk(List<String> hatalar, String deger, String alan, int enUzun) {
        if (deger != null && deger.length() > enUzun) hatalar.add(alan + " en fazla " + enUzun + " karakter olabilir.");
    }

    static void telefon(List<String> hatalar, String telefon) {
        if (!telefon.matches("0[0-9]{10}")) hatalar.add("Telefonu 0 ile başlayan 11 hane olarak girin.");
    }

    static void eposta(List<String> hatalar, String eposta) {
        if (eposta != null && !eposta.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) hatalar.add("Geçerli bir e-posta girin.");
        uzunluk(hatalar, eposta, "E-posta", 100);
    }

    static void hesapAdi(List<String> hatalar, String ad) {
        if (ad == null || !ad.matches("[a-z0-9._]{3,30}"))
            hatalar.add("Kullanıcı adı 3-30 karakter olmalı; küçük harf (a-z), rakam, nokta ve alt çizgi içerebilir.");
    }

    /** bcrypt yalnızca ilk 72 baytı kullandığı için daha uzun şifre kabul edilmez. */
    static void sifre(List<String> hatalar, String s) {
        if (s.length() < 8 || s.getBytes(StandardCharsets.UTF_8).length > 72
                || s.chars().noneMatch(Character::isLetter) || s.chars().noneMatch(Character::isDigit))
            hatalar.add("Şifre en az 8 karakter olmalı, harf ve rakam içermelidir.");
    }

    /** "0555 000 00 00" gibi yazılan telefondan boşlukları ve ayırıcıları atar. */
    static String telefonSadelestir(String t) {
        return t.replaceAll("[\\s()-]", "");
    }
}
