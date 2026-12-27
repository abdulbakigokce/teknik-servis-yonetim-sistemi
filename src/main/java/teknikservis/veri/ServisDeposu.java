package teknikservis.veri;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import teknikservis.model.DurumGecmisi;
import teknikservis.model.Kullanici;
import teknikservis.model.Rol;
import teknikservis.model.Secenek;
import teknikservis.model.ServisIslemi;
import teknikservis.model.ServisOzet;

public class ServisDeposu {
    private final Veritabani vt;

    public ServisDeposu(Veritabani vt) {
        this.vt = vt;
    }

    private static ServisOzet esle(ResultSet r) throws SQLException {
        return new ServisOzet(r.getInt("servis_id"), r.getString("ariza_aciklamasi"),
                r.getObject("teslim_alma_tarihi", LocalDateTime.class), r.getObject("teslim_tarihi", LocalDateTime.class),
                r.getInt("durum_id"), r.getString("durum_adi"), r.getString("tur_adi"), r.getString("marka_adi"),
                r.getString("model"), r.getString("seri_no"), r.getString("musteri"), r.getString("musteri_telefon"),
                Veritabani.sayi(r, "musteri_kullanici_id"), Veritabani.sayi(r, "teknisyen_id"), r.getString("teknisyen"),
                Veritabani.sayi(r, "teknisyen_kullanici_id"), r.getBigDecimal("toplam_ucret"));
    }

    /**
     * Servis kayıtlarını listeler. Teknisyen yalnızca kendisine atananları, müşteri yalnızca kendi
     * cihazlarının kayıtlarını görür; bu süzme sorgunun içinde yapılır.
     */
    public List<ServisOzet> listele(Kullanici k, String arama, Integer durumId, boolean yalnizAcik) throws SQLException {
        Integer teknisyen = k.rol() == Rol.TEKNISYEN ? k.id() : null;
        Integer musteri = k.rol() == Rol.MUSTERI ? k.id() : null;
        return vt.listele("""
                SELECT * FROM v_servis_ozet
                WHERE strpos(arama_metni(concat_ws(' ', servis_id, musteri, marka_adi, model, seri_no, ariza_aciklamasi, teknisyen)),
                             arama_metni(?)) > 0
                  AND (?::int IS NULL OR durum_id = ?::int)
                  AND (NOT ? OR durum_id <> 5)
                  AND (?::int IS NULL OR teknisyen_kullanici_id = ?::int)
                  AND (?::int IS NULL OR musteri_kullanici_id = ?::int)
                ORDER BY (durum_id = 5), teslim_alma_tarihi DESC, servis_id DESC
                """, ServisDeposu::esle, arama, durumId, durumId, yalnizAcik, teknisyen, teknisyen, musteri, musteri);
    }

    public Optional<ServisOzet> getir(int id) throws SQLException {
        return vt.tek("SELECT * FROM v_servis_ozet WHERE servis_id = ?", ServisDeposu::esle, id);
    }

    public List<ServisIslemi> islemler(int id) throws SQLException {
        return vt.listele("""
                SELECT islem_no, islem_aciklamasi, ucret, islem_tarihi FROM servis_islemleri WHERE servis_id = ? ORDER BY islem_no
                """, r -> new ServisIslemi(r.getInt(1), r.getString(2), r.getBigDecimal(3), r.getObject(4, LocalDateTime.class)), id);
    }

    public List<DurumGecmisi> gecmis(int id) throws SQLException {
        return vt.listele("""
                SELECT e.durum_adi AS eski, y.durum_adi AS yeni, g.degisiklik_zamani, k.kullanici_adi
                FROM durum_gecmisi g
                JOIN servis_durumlari y ON y.durum_id = g.yeni_durum_id
                LEFT JOIN servis_durumlari e ON e.durum_id = g.eski_durum_id
                LEFT JOIN kullanicilar k USING (kullanici_id)
                WHERE g.servis_id = ? ORDER BY g.gecmis_no
                """, r -> new DurumGecmisi(r.getString(1), r.getString(2), r.getObject(3, LocalDateTime.class), r.getString(4)), id);
    }

    public List<Secenek> durumlar() throws SQLException {
        return vt.listele("SELECT durum_id, durum_adi FROM servis_durumlari ORDER BY durum_id",
                r -> new Secenek(r.getInt(1), r.getString(2)));
    }

    // ---- Saklı yordam çağrıları ----

    /** Servis kaydını açar ve yordamın döndürdüğü kayıt numarasını verir. */
    public int ac(int cihazId, String ariza, Integer teknisyenId, int kullaniciId) throws SQLException {
        return vt.tek("CALL sp_servis_kaydi_ac(?, ?, ?::int, ?, NULL)",
                r -> r.getInt(1), cihazId, ariza, teknisyenId, kullaniciId).orElseThrow();
    }

    public void durumDegistir(int id, int yeniDurum, int kullaniciId) throws SQLException {
        vt.calistir("CALL sp_durum_degistir(?, ?, ?)", id, yeniDurum, kullaniciId);
    }

    public void islemEkle(int id, String aciklama, BigDecimal ucret) throws SQLException {
        vt.calistir("CALL sp_islem_ekle(?, ?, ?)", id, aciklama, ucret);
    }

    // ---- Doğrudan güncelleme ve silme ----

    public void guncelle(int id, String ariza, Integer teknisyenId) throws SQLException {
        vt.calistir("UPDATE servis_kayitlari SET ariza_aciklamasi = ?, teknisyen_id = ?::int WHERE servis_id = ?",
                ariza, teknisyenId, id);
    }

    public void islemSil(int id, int islemNo) throws SQLException {
        vt.calistir("DELETE FROM servis_islemleri WHERE servis_id = ? AND islem_no = ?", id, islemNo);
    }

    public void sil(int id) throws SQLException {
        vt.calistir("DELETE FROM servis_kayitlari WHERE servis_id = ?", id);
    }
}
