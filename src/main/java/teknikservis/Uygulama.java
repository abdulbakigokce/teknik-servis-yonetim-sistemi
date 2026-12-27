package teknikservis;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.Reader;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.Executors;
import teknikservis.model.Rol;
import teknikservis.sayfa.AnaSayfa;
import teknikservis.sayfa.CihazSayfasi;
import teknikservis.sayfa.GirisSayfasi;
import teknikservis.sayfa.MusteriSayfasi;
import teknikservis.sayfa.PersonelSayfasi;
import teknikservis.sayfa.RaporSayfasi;
import teknikservis.sayfa.ServisSayfasi;
import teknikservis.veri.CihazDeposu;
import teknikservis.veri.KullaniciDeposu;
import teknikservis.veri.MusteriDeposu;
import teknikservis.veri.PersonelDeposu;
import teknikservis.veri.RaporDeposu;
import teknikservis.veri.ServisDeposu;
import teknikservis.veri.Veritabani;
import teknikservis.web.Yonlendirici;

/** Programın başlangıcı: ayarları okur, sayfaları adreslere bağlar ve web sunucusunu açar. */
public class Uygulama {
    public static void main(String[] args) throws IOException {
        Path dosya = Path.of("ayarlar.properties");
        if (!Files.exists(dosya)) {
            System.err.println("ayarlar.properties bulunamadı. Programı proje klasöründen başlatın.");
            System.exit(1);
        }
        Properties ayar = new Properties();
        try (Reader r = Files.newBufferedReader(dosya, StandardCharsets.UTF_8)) {
            ayar.load(r);
        }
        Veritabani vt = new Veritabani(ayar.getProperty("veritabani.url"),
                ayar.getProperty("veritabani.kullanici"), ayar.getProperty("veritabani.sifre"));
        int port = Integer.parseInt(ayar.getProperty("port", "5080").strip());

        try {
            // Yalnızca bu bilgisayardan erişilir
            HttpServer sunucu = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
            sunucu.setExecutor(Executors.newFixedThreadPool(16));
            sunucu.createContext("/", sayfalar(vt));
            sunucu.start();
            System.out.println("Teknik Servis hazir: http://localhost:" + port + "  (durdurmak icin Ctrl+C)");
        } catch (BindException h) {
            System.err.println(port + " numarali port kullanimda. ayarlar.properties icindeki port degerini degistirin.");
            System.exit(1);
        }
    }

    /** Hangi adresi hangi rolün açabileceği burada görülür. */
    private static Yonlendirici sayfalar(Veritabani vt) {
        KullaniciDeposu kullanicilar = new KullaniciDeposu(vt);
        MusteriDeposu musteriler = new MusteriDeposu(vt);
        CihazDeposu cihazlar = new CihazDeposu(vt);
        PersonelDeposu personeller = new PersonelDeposu(vt);
        ServisDeposu servisler = new ServisDeposu(vt);

        GirisSayfasi giris = new GirisSayfasi(kullanicilar);
        AnaSayfa ana = new AnaSayfa(servisler);
        MusteriSayfasi musteri = new MusteriSayfasi(musteriler);
        CihazSayfasi cihaz = new CihazSayfasi(cihazlar, musteriler);
        ServisSayfasi servis = new ServisSayfasi(servisler, cihazlar, personeller);
        PersonelSayfasi personel = new PersonelSayfasi(personeller);
        RaporSayfasi rapor = new RaporSayfasi(new RaporDeposu(vt));

        Set<Rol> herkes = EnumSet.allOf(Rol.class);
        Set<Rol> yonetim = Rol.KAYIT_YONETENLER;
        Set<Rol> calisan = EnumSet.of(Rol.YONETICI, Rol.PERSONEL, Rol.TEKNISYEN);
        Set<Rol> yonetici = EnumSet.of(Rol.YONETICI);

        return new Yonlendirici(kullanicilar)
                .get("/Giris", null, giris::goster)
                .post("/Giris", null, giris::giris)
                .post("/Cikis", herkes, giris::cikis)
                .get("/Hesabim", herkes, giris::hesabim)
                .post("/Hesabim", herkes, giris::sifreDegistir)
                .get("/", herkes, ana::goster)

                .get("/Musteriler", yonetim, musteri::listele)
                .get("/Musteriler/Form", yonetim, musteri::form)
                .post("/Musteriler/Form", yonetim, musteri::kaydet)
                .get("/Musteriler/Form/{no}", yonetim, musteri::form)
                .post("/Musteriler/Form/{no}", yonetim, musteri::kaydet)
                .post("/Musteriler/Sil/{no}", yonetim, musteri::sil)

                .get("/Cihazlar", yonetim, cihaz::listele)
                .get("/Cihazlar/Form", yonetim, cihaz::form)
                .post("/Cihazlar/Form", yonetim, cihaz::kaydet)
                .get("/Cihazlar/Form/{no}", yonetim, cihaz::form)
                .post("/Cihazlar/Form/{no}", yonetim, cihaz::kaydet)
                .post("/Cihazlar/Sil/{no}", yonetim, cihaz::sil)
                .get("/Cihazlarim", EnumSet.of(Rol.MUSTERI), cihaz::cihazlarim)

                .get("/Servisler", herkes, servis::listele)
                .get("/Servisler/Detay/{no}", herkes, servis::detay)
                .get("/Servisler/Ac", yonetim, servis::acFormu)
                .post("/Servisler/Ac", yonetim, servis::ac)
                .get("/Servisler/Duzenle/{no}", yonetim, servis::duzenleFormu)
                .post("/Servisler/Duzenle/{no}", yonetim, servis::duzenle)
                .post("/Servisler/Sil/{no}", yonetim, servis::sil)
                .post("/Servisler/Durum/{no}", calisan, servis::durumDegistir)
                .post("/Servisler/Islem/{no}", calisan, servis::islemEkle)
                .post("/Servisler/IslemSil/{no}/{no}", calisan, servis::islemSil)

                .get("/Personel", yonetici, personel::listele)
                .get("/Personel/Form", yonetici, personel::form)
                .post("/Personel/Form", yonetici, personel::kaydet)
                .get("/Personel/Form/{no}", yonetici, personel::form)
                .post("/Personel/Form/{no}", yonetici, personel::kaydet)
                .post("/Personel/Sil/{no}", yonetici, personel::sil)
                .get("/Raporlar", yonetici, rapor::goster);
    }
}
