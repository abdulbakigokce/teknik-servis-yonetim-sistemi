-- ============================================================
-- Teknik Servis Yönetim Sistemi  |  BMT-311
-- 01: Tablolar, kısıtlar, indeksler ve görünüm
-- "teknik_servis_java" veritabanına bağlıyken çalıştırılır.
-- Betik baştan çalıştırılırsa eski tabloları siler ve yeniden kurar.
-- ============================================================
SET client_encoding = 'UTF8';
SET client_min_messages = warning;

CREATE EXTENSION IF NOT EXISTS pgcrypto;   -- şifre özeti için crypt() ve gen_salt()

DROP VIEW  IF EXISTS v_servis_ozet;
DROP TABLE IF EXISTS durum_gecmisi, servis_islemleri, servis_kayitlari, servis_durumlari,
                     cihazlar, markalar, cihaz_turleri, musteriler, personeller,
                     kullanicilar, roller CASCADE;

-- ---------- Kullanıcılar ve roller ----------
CREATE TABLE roller (
    rol_id   SMALLINT    PRIMARY KEY,
    rol_adi  VARCHAR(30) NOT NULL UNIQUE
);

CREATE TABLE kullanicilar (
    kullanici_id      INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kullanici_adi     VARCHAR(30)  NOT NULL UNIQUE
                      CHECK (kullanici_adi ~ '^[a-z0-9._]{3,30}$'),
    sifre_ozeti       VARCHAR(100) NOT NULL,
    rol_id            SMALLINT     NOT NULL REFERENCES roller (rol_id),
    aktif             BOOLEAN      NOT NULL DEFAULT TRUE,
    olusturma_tarihi  TIMESTAMP    NOT NULL DEFAULT LOCALTIMESTAMP(0)
);

CREATE TABLE personeller (
    personel_id   INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ad            VARCHAR(50) NOT NULL CHECK (btrim(ad) <> ''),
    soyad         VARCHAR(50) NOT NULL CHECK (btrim(soyad) <> ''),
    telefon       CHAR(11)    NOT NULL UNIQUE CHECK (telefon ~ '^0[0-9]{10}$'),
    kullanici_id  INTEGER     NOT NULL UNIQUE REFERENCES kullanicilar (kullanici_id)
);

CREATE TABLE musteriler (
    musteri_id    INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ad            VARCHAR(50)  NOT NULL CHECK (btrim(ad) <> ''),
    soyad         VARCHAR(50)  NOT NULL CHECK (btrim(soyad) <> ''),
    telefon       CHAR(11)     NOT NULL UNIQUE CHECK (telefon ~ '^0[0-9]{10}$'),
    eposta        VARCHAR(100) UNIQUE CHECK (eposta LIKE '%_@_%._%'),
    adres         VARCHAR(250),
    kullanici_id  INTEGER      UNIQUE REFERENCES kullanicilar (kullanici_id) ON DELETE SET NULL,
    kayit_tarihi  DATE         NOT NULL DEFAULT CURRENT_DATE
);

-- ---------- Cihazlar ----------
CREATE TABLE cihaz_turleri (
    tur_id   SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tur_adi  VARCHAR(40) NOT NULL UNIQUE
);

CREATE TABLE markalar (
    marka_id   SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    marka_adi  VARCHAR(40) NOT NULL UNIQUE
);

CREATE TABLE cihazlar (
    cihaz_id    INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    musteri_id  INTEGER     NOT NULL REFERENCES musteriler (musteri_id)  ON DELETE RESTRICT,
    tur_id      SMALLINT    NOT NULL REFERENCES cihaz_turleri (tur_id)   ON DELETE RESTRICT,
    marka_id    SMALLINT    NOT NULL REFERENCES markalar (marka_id)      ON DELETE RESTRICT,
    model       VARCHAR(60) NOT NULL CHECK (btrim(model) <> ''),
    seri_no     VARCHAR(50) NOT NULL UNIQUE CHECK (btrim(seri_no) <> '')
);

-- ---------- Servis kayıtları ----------
CREATE TABLE servis_durumlari (
    durum_id   SMALLINT    PRIMARY KEY,      -- 1..5: iş akışındaki sıra
    durum_adi  VARCHAR(30) NOT NULL UNIQUE
);

CREATE TABLE servis_kayitlari (
    servis_id           INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cihaz_id            INTEGER       NOT NULL REFERENCES cihazlar (cihaz_id)         ON DELETE RESTRICT,
    teknisyen_id        INTEGER       REFERENCES personeller (personel_id)            ON DELETE RESTRICT,
    durum_id            SMALLINT      NOT NULL DEFAULT 1 REFERENCES servis_durumlari (durum_id),
    ariza_aciklamasi    VARCHAR(500)  NOT NULL CHECK (btrim(ariza_aciklamasi) <> ''),
    teslim_alma_tarihi  TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP(0),
    -- "Bekliyor" dışındaki her kaydın bir teknisyeni olmalıdır
    CONSTRAINT ck_servis_teknisyen CHECK (durum_id = 1 OR teknisyen_id IS NOT NULL)
);

-- Zayıf varlık: işlem numarası yalnızca kendi servis kaydı içinde anlamlıdır
CREATE TABLE servis_islemleri (
    servis_id        INTEGER       NOT NULL REFERENCES servis_kayitlari (servis_id) ON DELETE CASCADE,
    islem_no         SMALLINT      NOT NULL,
    islem_aciklamasi VARCHAR(250)  NOT NULL CHECK (btrim(islem_aciklamasi) <> ''),
    ucret            NUMERIC(10,2) NOT NULL DEFAULT 0 CHECK (ucret >= 0),
    islem_tarihi     TIMESTAMP     NOT NULL DEFAULT LOCALTIMESTAMP(0),
    PRIMARY KEY (servis_id, islem_no)
);

-- Zayıf varlık: yalnızca tetikleyici tarafından doldurulur
CREATE TABLE durum_gecmisi (
    servis_id          INTEGER   NOT NULL REFERENCES servis_kayitlari (servis_id) ON DELETE CASCADE,
    gecmis_no          SMALLINT  NOT NULL,
    eski_durum_id      SMALLINT  REFERENCES servis_durumlari (durum_id),
    yeni_durum_id      SMALLINT  NOT NULL REFERENCES servis_durumlari (durum_id),
    degisiklik_zamani  TIMESTAMP NOT NULL DEFAULT LOCALTIMESTAMP(0),
    kullanici_id       INTEGER   REFERENCES kullanicilar (kullanici_id) ON DELETE SET NULL,
    PRIMARY KEY (servis_id, gecmis_no)
);

-- ---------- İndeksler ----------
CREATE INDEX ix_cihazlar_musteri   ON cihazlar (musteri_id);
CREATE INDEX ix_servis_cihaz       ON servis_kayitlari (cihaz_id);
CREATE INDEX ix_servis_teknisyen   ON servis_kayitlari (teknisyen_id);
CREATE INDEX ix_servis_durum       ON servis_kayitlari (durum_id);
CREATE INDEX ix_islem_tarih        ON servis_islemleri (islem_tarihi);
-- Bir cihazın aynı anda en fazla bir açık (teslim edilmemiş) kaydı olabilir
CREATE UNIQUE INDEX ux_servis_acik_cihaz ON servis_kayitlari (cihaz_id) WHERE durum_id <> 5;

-- ---------- Görünüm ----------
-- Toplam ücret ve teslim tarihi türetilmiş özniteliktir; saklanmaz, burada hesaplanır.
CREATE VIEW v_servis_ozet AS
SELECT s.servis_id,
       s.ariza_aciklamasi,
       s.teslim_alma_tarihi,
       (SELECT max(g.degisiklik_zamani) FROM durum_gecmisi g
         WHERE g.servis_id = s.servis_id AND g.yeni_durum_id = 5)            AS teslim_tarihi,
       s.durum_id, d.durum_adi,
       c.cihaz_id, t.tur_adi, m.marka_adi, c.model, c.seri_no,
       mu.musteri_id, mu.ad || ' ' || mu.soyad                               AS musteri,
       mu.telefon                                                            AS musteri_telefon,
       mu.kullanici_id                                                       AS musteri_kullanici_id,
       s.teknisyen_id, p.ad || ' ' || p.soyad                                AS teknisyen,
       p.kullanici_id                                                        AS teknisyen_kullanici_id,
       (SELECT coalesce(sum(i.ucret), 0) FROM servis_islemleri i
         WHERE i.servis_id = s.servis_id)                                    AS toplam_ucret
FROM servis_kayitlari s
JOIN servis_durumlari d ON d.durum_id   = s.durum_id
JOIN cihazlar c         ON c.cihaz_id   = s.cihaz_id
JOIN cihaz_turleri t    ON t.tur_id     = c.tur_id
JOIN markalar m         ON m.marka_id   = c.marka_id
JOIN musteriler mu      ON mu.musteri_id = c.musteri_id
LEFT JOIN personeller p ON p.personel_id = s.teknisyen_id;
