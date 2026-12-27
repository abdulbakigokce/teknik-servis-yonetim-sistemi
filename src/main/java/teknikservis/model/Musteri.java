package teknikservis.model;

import java.time.LocalDate;

public record Musteri(int id, String ad, String soyad, String telefon, String eposta, String adres,
                      String kullaniciAdi, LocalDate kayitTarihi, int cihazSayisi) {
    public String adSoyad() {
        return ad + " " + soyad;
    }
}
