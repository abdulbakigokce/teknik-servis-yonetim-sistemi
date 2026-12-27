package teknikservis.model;

/** Giriş yapmış kişi. */
public record Kullanici(int id, String adSoyad, Rol rol) {

    public boolean kayitYonetir() {
        return Rol.KAYIT_YONETENLER.contains(rol);
    }

    /** Kaydı değiştirebilir mi? Teknisyen yalnızca kendi işlerini değiştirebilir. */
    public boolean degistirebilir(ServisOzet s) {
        return kayitYonetir() || (rol == Rol.TEKNISYEN && Integer.valueOf(id).equals(s.teknisyenKullaniciId()));
    }

    /** Kaydı görebilir mi? Müşteri yalnızca kendi kayıtlarını görebilir. */
    public boolean gorebilir(ServisOzet s) {
        return degistirebilir(s) || (rol == Rol.MUSTERI && Integer.valueOf(id).equals(s.musteriKullaniciId()));
    }
}
