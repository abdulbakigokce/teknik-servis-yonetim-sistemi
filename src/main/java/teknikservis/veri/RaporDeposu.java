package teknikservis.veri;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import teknikservis.model.RaporSatiri;

public class RaporDeposu {
    private final Veritabani vt;

    public RaporDeposu(Veritabani vt) {
        this.vt = vt;
    }

    private static RaporSatiri esle(ResultSet r) throws SQLException {
        return new RaporSatiri(r.getString(1), r.getLong(2), r.getBigDecimal(3));
    }

    public List<RaporSatiri> durumDagilimi() throws SQLException {
        return vt.listele("""
                SELECT d.durum_adi, count(s.servis_id), 0::numeric
                FROM servis_durumlari d LEFT JOIN servis_kayitlari s USING (durum_id)
                GROUP BY d.durum_id, d.durum_adi ORDER BY d.durum_id
                """, RaporDeposu::esle);
    }

    public List<RaporSatiri> markalar(LocalDate bas, LocalDate bit) throws SQLException {
        return vt.listele("""
                SELECT marka_adi, count(*), sum(toplam_ucret) FROM v_servis_ozet
                WHERE teslim_alma_tarihi >= ?::date AND teslim_alma_tarihi < ?::date + 1
                GROUP BY marka_adi ORDER BY 2 DESC, 1
                """, RaporDeposu::esle, bas, bit);
    }

    public List<RaporSatiri> aylikUcret(LocalDate bas, LocalDate bit) throws SQLException {
        return vt.listele("""
                SELECT to_char(date_trunc('month', islem_tarihi), 'MM.YYYY'), count(*), sum(ucret) FROM servis_islemleri
                WHERE islem_tarihi >= ?::date AND islem_tarihi < ?::date + 1
                GROUP BY date_trunc('month', islem_tarihi) ORDER BY date_trunc('month', islem_tarihi)
                """, RaporDeposu::esle, bas, bit);
    }

    public List<RaporSatiri> teknisyenler(LocalDate bas, LocalDate bit) throws SQLException {
        return vt.listele("""
                SELECT p.ad || ' ' || p.soyad, count(v.servis_id), coalesce(sum(v.toplam_ucret), 0)
                FROM personeller p
                JOIN kullanicilar k ON k.kullanici_id = p.kullanici_id AND k.rol_id = 3
                LEFT JOIN v_servis_ozet v ON v.teknisyen_id = p.personel_id AND v.durum_id >= 4
                     AND v.teslim_alma_tarihi >= ?::date AND v.teslim_alma_tarihi < ?::date + 1
                GROUP BY p.personel_id, p.ad, p.soyad ORDER BY 2 DESC, 1
                """, RaporDeposu::esle, bas, bit);
    }
}
