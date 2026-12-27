package teknikservis.veri;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import teknikservis.model.Kullanici;
import teknikservis.model.Rol;

public class KullaniciDeposu {
    private final Veritabani vt;

    public KullaniciDeposu(Veritabani vt) {
        this.vt = vt;
    }

    /** Şifre, saklanan bcrypt özetiyle veritabanında karşılaştırılır. */
    public Optional<Kullanici> giris(String kullaniciAdi, String sifre) throws SQLException {
        return vt.tek("""
                SELECT k.kullanici_id, k.rol_id,
                       coalesce(p.ad || ' ' || p.soyad, m.ad || ' ' || m.soyad, k.kullanici_adi) AS ad_soyad
                FROM kullanicilar k
                LEFT JOIN personeller p ON p.kullanici_id = k.kullanici_id
                LEFT JOIN musteriler m ON m.kullanici_id = k.kullanici_id
                WHERE k.kullanici_adi = ? AND k.aktif AND k.sifre_ozeti = crypt(?, k.sifre_ozeti)
                """,
                r -> new Kullanici(r.getInt("kullanici_id"), r.getString("ad_soyad"), Rol.bul(r.getInt("rol_id"))),
                kullaniciAdi.strip().toLowerCase(Locale.ROOT), sifre);
    }

    /** Hesap hâlâ var, aktif ve rolü değişmemiş mi? */
    public boolean gecerliMi(Kullanici k) throws SQLException {
        return vt.tek("SELECT 1 FROM kullanicilar WHERE kullanici_id = ? AND aktif AND rol_id = ?",
                r -> true, k.id(), k.rol().id).isPresent();
    }

    public boolean sifreDegistir(int kullaniciId, String eski, String yeni) throws SQLException {
        return vt.calistir("""
                UPDATE kullanicilar SET sifre_ozeti = crypt(?, gen_salt('bf', 10))
                WHERE kullanici_id = ? AND sifre_ozeti = crypt(?, sifre_ozeti)
                """, yeni, kullaniciId, eski) == 1;
    }

    // Aşağıdaki yöntemler, personel ve müşteri kaydıyla aynı transaction içinde çağrılır

    static int hesapAc(Connection bag, String ad, String sifre, Rol rol) throws SQLException {
        return (Integer) Veritabani.deger(bag, """
                INSERT INTO kullanicilar (kullanici_adi, sifre_ozeti, rol_id)
                VALUES (?, crypt(?, gen_salt('bf', 10)), ?) RETURNING kullanici_id
                """, ad, sifre, rol.id);
    }

    static void sifreYaz(Connection bag, int kullaniciId, String sifre) throws SQLException {
        Veritabani.deger(bag, "UPDATE kullanicilar SET sifre_ozeti = crypt(?, gen_salt('bf', 10)) WHERE kullanici_id = ?",
                sifre, kullaniciId);
    }

    static void hesapSil(Connection bag, int kullaniciId) throws SQLException {
        Veritabani.deger(bag, "DELETE FROM kullanicilar WHERE kullanici_id = ?", kullaniciId);
    }
}
