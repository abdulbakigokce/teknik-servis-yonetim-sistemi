-- ============================================================
-- 03: İlk verilerin yüklenmesi. Kişiler ve iletişim bilgileri kurgusaldır.
-- 01 ve 02 numaralı betiklerden sonra bir kez çalıştırılır.
-- ============================================================
SET client_encoding = 'UTF8';
SET client_min_messages = warning;

BEGIN;

INSERT INTO roller VALUES (1,'Yönetici'), (2,'Servis Personeli'), (3,'Teknisyen'), (4,'Müşteri');

INSERT INTO servis_durumlari VALUES
 (1,'Bekliyor'), (2,'İnceleniyor'), (3,'Tamir Ediliyor'), (4,'Tamamlandı'), (5,'Teslim Edildi');

INSERT INTO cihaz_turleri (tur_adi) VALUES
 ('Dizüstü Bilgisayar'), ('Masaüstü Bilgisayar'), ('Telefon'), ('Tablet'), ('Yazıcı');

INSERT INTO markalar (marka_adi) VALUES
 ('Apple'), ('Asus'), ('Casper'), ('HP'), ('Lenovo'), ('Monster'), ('Samsung'), ('Xiaomi');

-- Demo hesapları (şifreler özetlenerek saklanır)
INSERT INTO kullanicilar (kullanici_adi, sifre_ozeti, rol_id)
SELECT v.ad, crypt(v.sifre, gen_salt('bf', 10)), v.rol
FROM (VALUES ('yonetici','Yonetici123',1), ('personel','Personel123',2),
             ('teknisyen','Teknisyen123',3), ('teknisyen2','Teknisyen123',3),
             ('musteri','Musteri123',4),   ('musteri2','Musteri123',4)) AS v(ad, sifre, rol);

INSERT INTO personeller (ad, soyad, telefon, kullanici_id)
SELECT v.ad, v.soyad, v.tel, k.kullanici_id
FROM (VALUES ('Selin','Aydın','05550000001','yonetici'), ('Burak','Şahin','05550000002','personel'),
             ('Emre','Koç','05550000003','teknisyen'),   ('Zeynep','Işık','05550000004','teknisyen2'))
     AS v(ad, soyad, tel, hesap)
JOIN kullanicilar k ON k.kullanici_adi = v.hesap;

INSERT INTO musteriler (ad, soyad, telefon, eposta, adres, kullanici_id, kayit_tarihi)
SELECT v.ad, v.soyad, v.tel, v.eposta, v.adres, k.kullanici_id, CURRENT_DATE - v.gun
FROM (VALUES ('Ayşe','Yılmaz','05550000101','ayse.yilmaz@example.com','Çankaya / Ankara','musteri',120),
             ('Mehmet','Demir','05550000102','mehmet.demir@example.com','Yenimahalle / Ankara','musteri2',95),
             ('Elif','Çelik','05550000103','elif.celik@example.com','Keçiören / Ankara',NULL,70),
             ('Can','Öztürk','05550000104',NULL,'Etimesgut / Ankara',NULL,41),
             ('Derya','Güneş','05550000105','derya.gunes@example.com','Mamak / Ankara',NULL,18),
             ('Hakan','Arslan','05550000106',NULL,'Gölbaşı / Ankara',NULL,6))
     AS v(ad, soyad, tel, eposta, adres, hesap, gun)
LEFT JOIN kullanicilar k ON k.kullanici_adi = v.hesap;

INSERT INTO cihazlar (musteri_id, tur_id, marka_id, model, seri_no)
SELECT mu.musteri_id, t.tur_id, m.marka_id, v.model, v.seri
FROM (VALUES ('05550000101','Dizüstü Bilgisayar','Lenovo','IdeaPad 5','LNV-1001'),
             ('05550000101','Telefon','Samsung','Galaxy A54','SMS-1002'),
             ('05550000102','Dizüstü Bilgisayar','Monster','Abra A5','MNS-1003'),
             ('05550000103','Telefon','Apple','iPhone 13','APL-1004'),
             ('05550000103','Yazıcı','HP','LaserJet M110w','HPP-1005'),
             ('05550000104','Masaüstü Bilgisayar','Casper','Nirvana M300','CSP-1006'),
             ('05550000105','Tablet','Samsung','Galaxy Tab S9','SMS-1007'),
             ('05550000105','Dizüstü Bilgisayar','Asus','VivoBook 15','ASS-1008'),
             ('05550000106','Telefon','Xiaomi','Redmi Note 13','XMI-1009'))
     AS v(tel, tur, marka, model, seri)
JOIN musteriler mu   ON mu.telefon  = v.tel
JOIN cihaz_turleri t ON t.tur_adi   = v.tur
JOIN markalar m      ON m.marka_adi = v.marka;

-- Örnek servis kayıtları, uygulamanın kullandığı prosedürlerle oluşturulur.
-- Yardımcı prosedür kaydı açar, işlemleri ekler, durumu ilerletir ve tarihleri geriye alır.
CREATE PROCEDURE ornek_servis(p_seri TEXT, p_ariza TEXT, p_tekn TEXT, p_durum INT, p_gun INT, p_islemler JSONB)
LANGUAGE plpgsql AS $$
DECLARE
    v_id INTEGER; v_cihaz INTEGER; v_i JSONB; v_tek INTEGER; v_tk INTEGER; v_pk INTEGER;
    v_bas TIMESTAMP := date_trunc('day', LOCALTIMESTAMP) - make_interval(days => p_gun) + INTERVAL '10 hours';
BEGIN
    SELECT p.personel_id, k.kullanici_id INTO v_tek, v_tk
      FROM personeller p JOIN kullanicilar k USING (kullanici_id) WHERE k.kullanici_adi = p_tekn;
    SELECT kullanici_id INTO v_pk FROM kullanicilar WHERE kullanici_adi = 'personel';

    SELECT cihaz_id INTO v_cihaz FROM cihazlar WHERE seri_no = p_seri;

    CALL sp_servis_kaydi_ac(v_cihaz, p_ariza, v_tek, v_pk, v_id);
    UPDATE servis_kayitlari SET teslim_alma_tarihi = v_bas WHERE servis_id = v_id;

    FOR v_i IN SELECT * FROM jsonb_array_elements(p_islemler) LOOP
        CALL sp_islem_ekle(v_id, v_i->>0, (v_i->>1)::NUMERIC);
    END LOOP;
    UPDATE servis_islemleri SET islem_tarihi = v_bas + islem_no * INTERVAL '26 hours' WHERE servis_id = v_id;

    FOR d IN 2..p_durum LOOP
        CALL sp_durum_degistir(v_id, d, CASE WHEN d = 5 THEN v_pk ELSE v_tk END);
    END LOOP;
    UPDATE durum_gecmisi SET degisiklik_zamani = v_bas + (gecmis_no - 1) * INTERVAL '25 hours' WHERE servis_id = v_id;
END;
$$;

CALL ornek_servis('LNV-1001','Ekranda dikey çizgiler var.','teknisyen',5,110,'[["Ekran paneli değişimi",3200],["Test ve temizlik",250]]');
CALL ornek_servis('MNS-1003','Oyun sırasında aşırı ısınıp kapanıyor.','teknisyen2',5,88,'[["Fan temizliği ve termal macun yenileme",650]]');
CALL ornek_servis('APL-1004','Batarya çok hızlı bitiyor.','teknisyen',5,62,'[["Batarya değişimi",1800]]');
CALL ornek_servis('HPP-1005','Kağıt sıkıştırıyor.','teknisyen2',5,45,'[["Kağıt alma merdanesi değişimi",420]]');
CALL ornek_servis('SMS-1002','Şarj soketi temassızlık yapıyor.','teknisyen',5,30,'[["Şarj soketi değişimi",750]]');
CALL ornek_servis('LNV-1001','Batarya şarj olmuyor.','teknisyen',3,6,'[["Batarya ve adaptör ölçümü",0],["Batarya değişimi",1450]]');
CALL ornek_servis('CSP-1006','Bilgisayar açılmıyor, güç ışığı yanmıyor.','teknisyen2',4,9,'[["Güç kaynağı değişimi",1100]]');
CALL ornek_servis('SMS-1007','Dokunmatik ekranın sol yarısı çalışmıyor.','teknisyen',2,3,'[]');
CALL ornek_servis('ASS-1008','Klavyede bazı tuşlar basmıyor.','teknisyen2',1,1,'[]');
CALL ornek_servis('XMI-1009','Suya düştü, açılmıyor.',NULL,1,0,'[]');
UPDATE servis_kayitlari SET teslim_alma_tarihi = LOCALTIMESTAMP(0)
 WHERE teslim_alma_tarihi > LOCALTIMESTAMP;
UPDATE durum_gecmisi SET degisiklik_zamani = LOCALTIMESTAMP(0) WHERE degisiklik_zamani > LOCALTIMESTAMP;

DROP PROCEDURE ornek_servis;

COMMIT;
