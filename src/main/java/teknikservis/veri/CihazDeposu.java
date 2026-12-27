package teknikservis.veri;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import teknikservis.model.Cihaz;
import teknikservis.model.Secenek;

public class CihazDeposu {
    private static final String SEC = """
            SELECT c.*, t.tur_adi, ma.marka_adi, mu.ad || ' ' || mu.soyad AS musteri,
                   (SELECT count(*) FROM servis_kayitlari s WHERE s.cihaz_id = c.cihaz_id) AS servis_sayisi
            FROM cihazlar c
            JOIN cihaz_turleri t USING (tur_id)
            JOIN markalar ma USING (marka_id)
            JOIN musteriler mu USING (musteri_id)
            """;

    private final Veritabani vt;

    public CihazDeposu(Veritabani vt) {
        this.vt = vt;
    }

    private static Cihaz esle(ResultSet r) throws SQLException {
        return new Cihaz(r.getInt("cihaz_id"), r.getInt("musteri_id"), r.getInt("tur_id"), r.getString("marka_adi"),
                r.getString("model"), r.getString("seri_no"), r.getString("musteri"), r.getString("tur_adi"),
                r.getInt("servis_sayisi"));
    }

    /** turId null ise bütün türler listelenir. */
    public List<Cihaz> listele(String arama, Integer turId) throws SQLException {
        return vt.listele(SEC + """
                WHERE strpos(arama_metni(concat_ws(' ', ma.marka_adi, c.model, c.seri_no, mu.ad, mu.soyad)), arama_metni(?)) > 0
                  AND (?::int IS NULL OR c.tur_id = ?::int)
                ORDER BY mu.ad, mu.soyad, ma.marka_adi, c.model
                """, CihazDeposu::esle, arama, turId, turId);
    }

    public List<Cihaz> musterinin(int kullaniciId) throws SQLException {
        return vt.listele(SEC + "WHERE mu.kullanici_id = ? ORDER BY ma.marka_adi, c.model", CihazDeposu::esle, kullaniciId);
    }

    /** Üzerinde açık servis kaydı olmayan cihazlar (yeni kayıt açılabilecekler). */
    public List<Cihaz> serviseUygun() throws SQLException {
        return vt.listele(SEC + """
                WHERE NOT EXISTS (SELECT 1 FROM servis_kayitlari s WHERE s.cihaz_id = c.cihaz_id AND s.durum_id <> 5)
                ORDER BY mu.ad, mu.soyad, ma.marka_adi
                """, CihazDeposu::esle);
    }

    public Optional<Cihaz> getir(int id) throws SQLException {
        return vt.tek(SEC + "WHERE c.cihaz_id = ?", CihazDeposu::esle, id);
    }

    public List<Secenek> turler() throws SQLException {
        return vt.listele("SELECT tur_id, tur_adi FROM cihaz_turleri ORDER BY tur_adi",
                r -> new Secenek(r.getInt(1), r.getString(2)));
    }

    public List<Secenek> markalar() throws SQLException {
        return vt.listele("SELECT marka_id, marka_adi FROM markalar ORDER BY marka_adi",
                r -> new Secenek(r.getInt(1), r.getString(2)));
    }

    public void ekle(Cihaz c) throws SQLException {
        vt.islem(bag -> Veritabani.deger(bag, """
                INSERT INTO cihazlar (musteri_id, tur_id, marka_id, model, seri_no) VALUES (?, ?, ?, ?, ?)
                """, c.musteriId(), c.turId(), markaId(bag, c.marka()), c.model(), c.seriNo()));
    }

    public void guncelle(Cihaz c) throws SQLException {
        vt.islem(bag -> Veritabani.deger(bag, """
                UPDATE cihazlar SET musteri_id = ?, tur_id = ?, marka_id = ?, model = ?, seri_no = ? WHERE cihaz_id = ?
                """, c.musteriId(), c.turId(), markaId(bag, c.marka()), c.model(), c.seriNo(), c.id()));
    }

    public void sil(int id) throws SQLException {
        vt.calistir("DELETE FROM cihazlar WHERE cihaz_id = ?", id);
    }

    /** Marka listede yoksa ekler; "asus" ile "Asus" aynı marka sayılır. */
    private static int markaId(Connection bag, String marka) throws SQLException {
        Object id = Veritabani.deger(bag,
                "SELECT marka_id FROM markalar WHERE arama_metni(marka_adi) = arama_metni(?)", marka);
        if (id == null) id = Veritabani.deger(bag, "INSERT INTO markalar (marka_adi) VALUES (?) RETURNING marka_id", marka);
        return ((Number) id).intValue();
    }
}
