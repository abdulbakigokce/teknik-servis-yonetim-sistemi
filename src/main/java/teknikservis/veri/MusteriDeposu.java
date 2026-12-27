package teknikservis.veri;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import teknikservis.model.Musteri;
import teknikservis.model.Rol;

public class MusteriDeposu {
    private static final String SEC = """
            SELECT m.*, k.kullanici_adi,
                   (SELECT count(*) FROM cihazlar c WHERE c.musteri_id = m.musteri_id) AS cihaz_sayisi
            FROM musteriler m LEFT JOIN kullanicilar k USING (kullanici_id)
            """;

    private final Veritabani vt;

    public MusteriDeposu(Veritabani vt) {
        this.vt = vt;
    }

    private static Musteri esle(ResultSet r) throws SQLException {
        return new Musteri(r.getInt("musteri_id"), r.getString("ad"), r.getString("soyad"), r.getString("telefon"),
                r.getString("eposta"), r.getString("adres"), r.getString("kullanici_adi"),
                r.getObject("kayit_tarihi", LocalDate.class), r.getInt("cihaz_sayisi"));
    }

    public List<Musteri> listele(String arama) throws SQLException {
        return vt.listele(SEC + """
                WHERE strpos(arama_metni(concat_ws(' ', m.ad, m.soyad, m.telefon, m.eposta)), arama_metni(?)) > 0
                ORDER BY m.ad, m.soyad
                """, MusteriDeposu::esle, arama);
    }

    public Optional<Musteri> getir(int id) throws SQLException {
        return vt.tek(SEC + "WHERE m.musteri_id = ?", MusteriDeposu::esle, id);
    }

    /** Müşteriyi ekler; hesapAdi doluysa aynı transaction içinde giriş hesabını da açar. */
    public void ekle(Musteri m, String hesapAdi, String sifre) throws SQLException {
        vt.islem(bag -> {
            Integer hesap = hesapAdi == null ? null : KullaniciDeposu.hesapAc(bag, hesapAdi, sifre, Rol.MUSTERI);
            Veritabani.deger(bag, """
                    INSERT INTO musteriler (ad, soyad, telefon, eposta, adres, kullanici_id)
                    VALUES (?, ?, ?, ?, ?, ?::int)
                    """, m.ad(), m.soyad(), m.telefon(), m.eposta(), m.adres(), hesap);
        });
    }

    public void guncelle(Musteri m, String hesapAdi, String sifre) throws SQLException {
        vt.islem(bag -> {
            Veritabani.deger(bag, """
                    UPDATE musteriler SET ad = ?, soyad = ?, telefon = ?, eposta = ?, adres = ? WHERE musteri_id = ?
                    """, m.ad(), m.soyad(), m.telefon(), m.eposta(), m.adres(), m.id());
            if (hesapAdi != null) {
                int hesap = KullaniciDeposu.hesapAc(bag, hesapAdi, sifre, Rol.MUSTERI);
                Veritabani.deger(bag, "UPDATE musteriler SET kullanici_id = ? WHERE musteri_id = ?", hesap, m.id());
            }
        });
    }

    public void sil(int id) throws SQLException {
        vt.islem(bag -> {
            Object hesap = Veritabani.deger(bag, "DELETE FROM musteriler WHERE musteri_id = ? RETURNING kullanici_id", id);
            if (hesap != null) KullaniciDeposu.hesapSil(bag, (Integer) hesap);
        });
    }
}
