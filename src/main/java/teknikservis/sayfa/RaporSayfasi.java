package teknikservis.sayfa;

import static teknikservis.web.Html.doldur;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;
import teknikservis.model.RaporSatiri;
import teknikservis.veri.RaporDeposu;
import teknikservis.web.Html;
import teknikservis.web.Istek;

/** Yönetici raporları. */
public class RaporSayfasi {
    private final RaporDeposu raporlar;

    public RaporSayfasi(RaporDeposu raporlar) {
        this.raporlar = raporlar;
    }

    public void goster(Istek i) throws IOException, SQLException {
        LocalDate bas = tarih(i.sorgu("bas"), LocalDate.now().minusMonths(6));
        LocalDate bit = tarih(i.sorgu("bit"), LocalDate.now());
        if (bit.isBefore(bas)) {
            LocalDate t = bas;
            bas = bit;
            bit = t;
        }
        List<RaporSatiri> aylar = raporlar.aylikUcret(bas, bit);
        BigDecimal toplam = aylar.stream().map(RaporSatiri::tutar).reduce(BigDecimal.ZERO, BigDecimal::add);
        StringBuilder teknisyenler = new StringBuilder();
        for (RaporSatiri t : raporlar.teknisyenler(bas, bit))
            teknisyenler.append(doldur("<tr><td>{ad}</td><td class=\"sag\">{adet}</td><td class=\"sag\">{tutar}</td></tr>",
                    "ad", t.ad(), "adet", t.adet(), "tutar", Html.para(t.tutar())));
        i.sayfa("Raporlar", doldur("""
                <h1>Raporlar</h1>
                <section><h2>Bütün kayıtların duruma göre dağılımı</h2>{!durumlar}</section>
                <form class="suzgec">
                    <label>Başlangıç <input type="date" name="bas" value="{bas}"></label>
                    <label>Bitiş <input type="date" name="bit" value="{bit}"></label>
                    <button class="dugme ikincil">Raporu göster</button>
                </form>
                <div class="detay">
                    <section><h2>Aylara göre servis ücreti</h2>{!aylar}<p>Seçilen aralıkta toplam: <strong>{toplam}</strong></p></section>
                    <section><h2>Servise en çok gelen markalar</h2>{!markalar}</section>
                </div>
                <section><h2>Teknisyenlerin tamamladığı işler</h2>
                <div class="tablo-kap"><table>
                <thead><tr><th>Teknisyen</th><th class="sag">Tamamlanan iş</th><th class="sag">Toplam ücret</th></tr></thead>
                <tbody>{!teknisyenler}</tbody></table></div></section>
                """, "durumlar", cubuklar(raporlar.durumDagilimi(), false), "bas", bas, "bit", bit,
                "aylar", cubuklar(aylar, true), "toplam", Html.para(toplam),
                "markalar", cubuklar(raporlar.markalar(bas, bit), false), "teknisyenler", teknisyenler));
    }

    private static LocalDate tarih(String metin, LocalDate varsayilan) {
        try {
            return metin.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") ? LocalDate.parse(metin) : varsayilan;
        } catch (DateTimeException h) {
            return varsayilan;
        }
    }

    /** Yatay çubuk grafik; en büyük değer %100 genişliktedir. */
    private static String cubuklar(List<RaporSatiri> liste, boolean tutar) {
        if (liste.isEmpty()) return "<p class=\"bos\">Bu aralıkta kayıt yok.</p>";
        BigDecimal enBuyuk = liste.stream().map(r -> deger(r, tutar)).reduce(BigDecimal.ZERO, BigDecimal::max);
        StringBuilder s = new StringBuilder("<ul class=\"cubuklar\">");
        for (RaporSatiri r : liste) {
            int yuzde = enBuyuk.signum() == 0 ? 0
                    : deger(r, tutar).multiply(BigDecimal.valueOf(100)).divide(enBuyuk, 0, RoundingMode.HALF_UP).intValue();
            s.append(doldur("<li><span>{ad}</span><i><b style=\"width:{yuzde}%\"></b></i><strong>{deger}</strong></li>",
                    "ad", r.ad(), "yuzde", yuzde, "deger", tutar ? Html.para(r.tutar()) : r.adet()));
        }
        return s.append("</ul>").toString();
    }

    private static BigDecimal deger(RaporSatiri r, boolean tutar) {
        return tutar ? r.tutar() : BigDecimal.valueOf(r.adet());
    }
}
