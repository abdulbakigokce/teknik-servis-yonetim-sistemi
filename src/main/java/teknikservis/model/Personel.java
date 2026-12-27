package teknikservis.model;

public record Personel(int id, String ad, String soyad, String telefon, int kullaniciId, String kullaniciAdi,
                       Rol rol, boolean aktif, int acikIs) {
    public String adSoyad() {
        return ad + " " + soyad;
    }
}
