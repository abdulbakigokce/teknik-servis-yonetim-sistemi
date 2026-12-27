# Teknik Servis Yönetim Sistemi (Java)

BMT-311 Veri Tabanı Yönetim Sistemleri dönem projesi. Java ve PostgreSQL ile yazılmış, cihaz onarım sürecini takip eden web uygulaması. Web çatısı kullanılmaz: JDK'nın kendi HTTP sunucusu ve JDBC yeterlidir. PostgreSQL sürücüsü `lib` klasöründedir.

## Kurulum

Gerekenler: JDK 17 veya üstü, PostgreSQL (16 ve 18 ile denendi) ve onunla gelen pgAdmin.

1. pgAdmin'de `postgres` kullanıcısıyla bağlanın ve `teknik_servis_java` adında, kodlaması `UTF8` olan yeni bir veritabanı oluşturun.
2. Yalnızca bu veritabanına sağ tıklayıp **Query Tool**'u açın. `veritabani` klasöründeki dosyaları sırayla açıp çalıştırın (F5):
   1. `01_tablolar.sql`
   2. `02_prosedur_ve_tetikleyiciler.sql`
   3. `03_ilk_veriler.sql`
   4. `04_yetkiler.sql`
3. Uygulamayı başlatın:
   - Windows: `calistir.bat` dosyasına çift tıklayın.
   - macOS / Linux: `sh calistir.sh`
   - IntelliJ IDEA: klasörü proje olarak açın ve `Uygulama` sınıfını çalıştırın.
4. Tarayıcıda http://localhost:5080 adresini açın.

PostgreSQL 5432 dışında bir portta çalışıyorsa `ayarlar.properties` içindeki adresi değiştirin. Veritabanını ilk hâline döndürmek için dört dosyayı baştan çalıştırın. `01_tablolar.sql` eski tabloları sildiği için başka bir veritabanında çalıştırmayın.

## Demo hesapları

| Rol | Kullanıcı adı | Şifre |
|---|---|---|
| Yönetici | `yonetici` | `Yonetici123` |
| Servis Personeli | `personel` | `Personel123` |
| Teknisyen | `teknisyen`, `teknisyen2` | `Teknisyen123` |
| Müşteri | `musteri`, `musteri2` | `Musteri123` |

Bu şifreler ve `servis_app` veritabanı şifresi yalnızca yerel deneme içindir.

## Paketler (`src/main/java/teknikservis`)

- `Uygulama`: başlangıç; hangi adresi hangi rolün açabildiği burada tanımlıdır
- `model`: veri sınıfları (record) ve roller
- `veri`: SQL sorgularını ve saklı yordam çağrılarını çalıştıran depo sınıfları
- `sayfa`: ekranlar ve form denetimleri
- `web`: istek, oturum, yönlendirme ve ortak sayfa düzeni

## Ders isterleri nerede?

| İster | Yer |
|---|---|
| CRUD ve arama | `sayfa/MusteriSayfasi`, `CihazSayfasi`, `ServisSayfasi`, `PersonelSayfasi` |
| Giriş paneli, şifre kontrolü | `sayfa/GirisSayfasi`, `veri/KullaniciDeposu` |
| Rol yetkileri | `Uygulama`, `model/Kullanici`, `web/Yonlendirici` |
| Stored procedure ve trigger | `veritabani/02_prosedur_ve_tetikleyiciler.sql` |
| Raporlar | `sayfa/RaporSayfasi`, `veri/RaporDeposu` |
