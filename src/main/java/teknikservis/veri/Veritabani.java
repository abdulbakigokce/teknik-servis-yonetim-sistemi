package teknikservis.veri;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC üzerine ince bir katman. Bütün sorgular PreparedStatement ile çalışır;
 * kullanıcıdan gelen değer hiçbir zaman SQL metnine eklenmez.
 */
public class Veritabani {
    private final String url, kullanici, sifre;

    public Veritabani(String url, String kullanici, String sifre) {
        this.url = url;
        this.kullanici = kullanici;
        this.sifre = sifre;
    }

    /** Sonuç satırını nesneye dönüştürür. */
    public interface Esleyici<T> {
        T esle(ResultSet r) throws SQLException;
    }

    /** Tek bir transaction içinde yapılacak iş. */
    public interface Is {
        void yap(Connection bag) throws SQLException;
    }

    private Connection baglan() throws SQLException {
        return DriverManager.getConnection(url, kullanici, sifre);
    }

    public <T> List<T> listele(String sql, Esleyici<T> esleyici, Object... prm) throws SQLException {
        try (Connection bag = baglan();
             PreparedStatement komut = hazirla(bag, sql, prm);
             ResultSet r = komut.executeQuery()) {
            List<T> liste = new ArrayList<>();
            while (r.next()) liste.add(esleyici.esle(r));
            return liste;
        }
    }

    public <T> Optional<T> tek(String sql, Esleyici<T> esleyici, Object... prm) throws SQLException {
        return listele(sql, esleyici, prm).stream().findFirst();
    }

    /** INSERT, UPDATE, DELETE veya CALL çalıştırır; etkilenen satır sayısını döndürür. */
    public int calistir(String sql, Object... prm) throws SQLException {
        try (Connection bag = baglan(); PreparedStatement komut = hazirla(bag, sql, prm)) {
            komut.execute();
            return komut.getUpdateCount();
        }
    }

    /** Birden çok komutu tek transaction içinde çalıştırır; hata olursa hepsi geri alınır. */
    public void islem(Is is) throws SQLException {
        try (Connection bag = baglan()) {
            bag.setAutoCommit(false);
            try {
                is.yap(bag);
                bag.commit();
            } catch (SQLException | RuntimeException h) {
                bag.rollback();
                throw h;
            }
        }
    }

    /** Transaction içinde bir komut çalıştırır; RETURNING veya SELECT varsa ilk değeri, yoksa null döndürür. */
    static Object deger(Connection bag, String sql, Object... prm) throws SQLException {
        try (PreparedStatement komut = hazirla(bag, sql, prm)) {
            if (!komut.execute()) return null;
            try (ResultSet r = komut.getResultSet()) {
                return r.next() ? r.getObject(1) : null;
            }
        }
    }

    private static PreparedStatement hazirla(Connection bag, String sql, Object... prm) throws SQLException {
        PreparedStatement komut = bag.prepareStatement(sql);
        for (int i = 0; i < prm.length; i++) komut.setObject(i + 1, prm[i]);
        return komut;
    }

    /** Boş olabilen tam sayı sütunu. */
    static Integer sayi(ResultSet r, String ad) throws SQLException {
        int n = r.getInt(ad);
        return r.wasNull() ? null : n;
    }
}
