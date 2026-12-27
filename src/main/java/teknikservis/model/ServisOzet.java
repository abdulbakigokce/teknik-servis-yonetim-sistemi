package teknikservis.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** v_servis_ozet görünümünün bir satırı. */
public record ServisOzet(int id, String ariza, LocalDateTime teslimAlma, LocalDateTime teslimTarihi,
                         int durumId, String durum, String tur, String marka, String model, String seriNo,
                         String musteri, String musteriTelefon, Integer musteriKullaniciId,
                         Integer teknisyenId, String teknisyen, Integer teknisyenKullaniciId,
                         BigDecimal toplamUcret) {
    public static final int TESLIM_EDILDI = 5;

    public String cihazAdi() {
        return marka + " " + model;
    }

    public boolean teslimEdildi() {
        return durumId == TESLIM_EDILDI;
    }
}
