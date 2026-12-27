package teknikservis.web;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import teknikservis.model.Secenek;

/** HTML üretimi için yardımcılar. */
public final class Html {
    private static final Locale TR = Locale.forLanguageTag("tr-TR");
    private static final DateTimeFormatter GUN = DateTimeFormatter.ofPattern("dd.MM.yyyy", TR);
    private static final DateTimeFormatter AN = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", TR);
    private static final DateTimeFormatter UZUN_GUN = DateTimeFormatter.ofPattern("d MMMM yyyy", TR);
    private static final Pattern YER = Pattern.compile("\\{(!?)([a-zA-Z][a-zA-Z0-9]*)}");

    private Html() { }

    /** Metni HTML içinde güvenle gösterilecek hâle getirir (XSS'e karşı). */
    public static String kacis(Object deger) {
        if (deger == null) return "";
        return deger.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    /**
     * Şablondaki yerleri doldurur: {ad} değeri kaçış uygulayarak, {!ad} ise hazır HTML olarak yazar.
     * Değerler "ad", değer, "ad", değer... sırasıyla verilir.
     */
    public static String doldur(String sablon, Object... adDeger) {
        Map<String, Object> degerler = new HashMap<>();
        for (int i = 0; i < adDeger.length; i += 2) degerler.put((String) adDeger[i], adDeger[i + 1]);
        Matcher m = YER.matcher(sablon);
        StringBuilder sonuc = new StringBuilder();
        while (m.find()) {
            String ad = m.group(2);
            if (!degerler.containsKey(ad)) throw new IllegalStateException("Şablonda değeri verilmeyen yer: " + ad);
            Object d = degerler.get(ad);
            String metin = m.group(1).isEmpty() ? kacis(d) : (d == null ? "" : d.toString());
            m.appendReplacement(sonuc, Matcher.quoteReplacement(metin));
        }
        return m.appendTail(sonuc).toString();
    }

    public static String gun(TemporalAccessor t) {
        return GUN.format(t);
    }

    public static String an(TemporalAccessor t) {
        return AN.format(t);
    }

    public static String uzunGun(TemporalAccessor t) {
        return UZUN_GUN.format(t);
    }

    public static String para(BigDecimal tutar) {
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(TR)).format(tutar) + " ₺";
    }

    /** Açılır liste seçenekleri; secili null olabilir. */
    public static String secenekler(List<Secenek> liste, Integer secili) {
        StringBuilder s = new StringBuilder();
        for (Secenek x : liste)
            s.append(doldur("<option value=\"{id}\"{!sec}>{ad}</option>",
                    "id", x.id(), "ad", x.ad(), "sec", Integer.valueOf(x.id()).equals(secili) ? " selected" : ""));
        return s.toString();
    }

    /** Form üstünde gösterilen hata listesi. */
    public static String hatalar(List<String> liste) {
        if (liste.isEmpty()) return "";
        StringBuilder s = new StringBuilder("<div class=\"form-hata validation-summary-errors\" role=\"alert\"><ul>");
        for (String h : liste) s.append("<li>").append(kacis(h)).append("</li>");
        return s.append("</ul></div>").toString();
    }
}
