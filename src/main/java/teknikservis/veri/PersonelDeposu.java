package teknikservis.veri;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import teknikservis.model.Personel;
import teknikservis.model.Rol;
import teknikservis.model.Secenek;

public class PersonelDeposu {
    private static final String SEC = """
            SELECT p.personel_id, p.ad, p.soyad, p.telefon, k.kullanici_id, k.kullanici_adi, k.aktif, k.rol_id,
                   (SELECT count(*) FROM servis_kayitlari s WHERE s.teknisyen_id = p.personel_id AND s.durum_id < 4) AS acik_is
            FROM personeller p
            JOIN kullanicilar k USING (kullanici_id)
            JOIN roller r USING (rol_id)
            """;

    private final Veritabani vt;

    public PersonelDeposu(Veritabani vt) {
        this.vt = vt;
    }

    private static Personel esle(ResultSet r) throws SQLException {
        return new Personel(r.getInt("personel_id"), r.getString("ad"), r.getString("soyad"), r.getString("telefon"),
                r.getInt("kullanici_id"), r.getString("kullanici_adi"), Rol.bul(r.getInt("rol_id")),
                r.getBoolean("aktif"), r.getInt("acik_is"));
    }

    public List<Personel> listele(String arama) throws SQLException {
        return vt.listele(SEC + """
                WHERE strpos(arama_metni(concat_ws(' ', p.ad, p.soyad, p.telefon, k.kullanici_adi, r.rol_adi)), arama_metni(?)) > 0
                ORDER BY k.rol_id, p.ad, p.soyad
                """, PersonelDeposu::esle, arama);
    }

    public Optional<Personel> getir(int id) throws SQLException {
        return vt.tek(SEC + "WHERE p.personel_id = ?", PersonelDeposu::esle, id);
    }

    public List<Secenek> teknisyenler() throws SQLException {
        return vt.listele("""
                SELECT p.personel_id, p.ad || ' ' || p.soyad FROM personeller p JOIN kullanicilar k USING (kullanici_id)
                WHERE k.rol_id = 3 AND k.aktif ORDER BY 2
                """, r -> new Secenek(r.getInt(1), r.getString(2)));
    }

    public void ekle(Personel p, String sifre) throws SQLException {
        vt.islem(bag -> {
            int hesap = KullaniciDeposu.hesapAc(bag, p.kullaniciAdi(), sifre, p.rol());
            Veritabani.deger(bag, "INSERT INTO personeller (ad, soyad, telefon, kullanici_id) VALUES (?, ?, ?, ?)",
                    p.ad(), p.soyad(), p.telefon(), hesap);
        });
    }

    /** yeniSifre null ise şifre değişmez. */
    public void guncelle(Personel p, String yeniSifre) throws SQLException {
        vt.islem(bag -> {
            Veritabani.deger(bag, "UPDATE personeller SET ad = ?, soyad = ?, telefon = ? WHERE personel_id = ?",
                    p.ad(), p.soyad(), p.telefon(), p.id());
            Veritabani.deger(bag, "UPDATE kullanicilar SET aktif = ? WHERE kullanici_id = ?", p.aktif(), p.kullaniciId());
            if (yeniSifre != null) KullaniciDeposu.sifreYaz(bag, p.kullaniciId(), yeniSifre);
        });
    }

    public void sil(Personel p) throws SQLException {
        vt.islem(bag -> {
            Veritabani.deger(bag, "DELETE FROM personeller WHERE personel_id = ?", p.id());
            KullaniciDeposu.hesapSil(bag, p.kullaniciId());
        });
    }
}
