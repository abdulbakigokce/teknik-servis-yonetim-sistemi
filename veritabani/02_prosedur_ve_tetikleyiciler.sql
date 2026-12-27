-- ============================================================
-- 02: Fonksiyon, saklı yordamlar (stored procedure) ve tetikleyiciler (trigger)
-- ============================================================
SET client_encoding = 'UTF8';
SET client_min_messages = warning;

-- Türkçe karakter ve büyük/küçük harf farkını yok sayarak arama yapmak için
CREATE OR REPLACE FUNCTION arama_metni(p_metin TEXT) RETURNS TEXT
LANGUAGE sql IMMUTABLE AS $$
    SELECT lower(translate(coalesce(p_metin, ''), 'ıİIşŞğĞüÜöÖçÇ', 'iiissgguuoocc'));
$$;

-- ------------------------------------------------------------
-- PROSEDÜR 1: Yeni servis kaydı açar. Kayıt "Bekliyor" durumunda başlar.
-- ------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_servis_kaydi_ac;
CREATE PROCEDURE sp_servis_kaydi_ac(
    IN    p_cihaz_id      INTEGER,
    IN    p_ariza         TEXT,
    IN    p_teknisyen_id  INTEGER,      -- NULL olabilir, sonradan atanır
    IN    p_kullanici_id  INTEGER,      -- işlemi yapan kullanıcı
    INOUT p_servis_id     INTEGER DEFAULT NULL)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
    v_acik INTEGER;
BEGIN
    PERFORM 1 FROM cihazlar WHERE cihaz_id = p_cihaz_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Seçilen cihaz bulunamadı.';
    END IF;

    IF btrim(coalesce(p_ariza, '')) = '' THEN
        RAISE EXCEPTION 'Arıza açıklaması boş olamaz.';
    END IF;

    SELECT servis_id INTO v_acik
      FROM servis_kayitlari WHERE cihaz_id = p_cihaz_id AND durum_id <> 5;
    IF FOUND THEN
        RAISE EXCEPTION 'Bu cihazın zaten açık bir servis kaydı var (No: %).', v_acik;
    END IF;

    PERFORM set_config('app.kullanici_id', coalesce(p_kullanici_id::text, ''), TRUE);

    INSERT INTO servis_kayitlari (cihaz_id, teknisyen_id, durum_id, ariza_aciklamasi)
    VALUES (p_cihaz_id, p_teknisyen_id, 1, btrim(p_ariza))
    RETURNING servis_id INTO p_servis_id;
END;
$$;

-- ------------------------------------------------------------
-- PROSEDÜR 2: Servis durumunu değiştirir. Akışta yalnızca bir adım ileri
-- veya bir adım geri gidilebilir; teslim edilen kayıt bir daha değişmez.
-- ------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_durum_degistir;
CREATE PROCEDURE sp_durum_degistir(
    IN p_servis_id     INTEGER,
    IN p_yeni_durum    INTEGER,
    IN p_kullanici_id  INTEGER)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
    v_kayit servis_kayitlari%ROWTYPE;
BEGIN
    SELECT * INTO v_kayit FROM servis_kayitlari WHERE servis_id = p_servis_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Servis kaydı bulunamadı.';
    ELSIF v_kayit.durum_id = 5 THEN
        RAISE EXCEPTION 'Teslim edilmiş bir kaydın durumu değiştirilemez.';
    ELSIF p_yeni_durum NOT BETWEEN 1 AND 5 OR abs(p_yeni_durum - v_kayit.durum_id) <> 1 THEN
        RAISE EXCEPTION 'Geçersiz durum geçişi: durumlar sırayla ilerler.';
    ELSIF p_yeni_durum > 1 AND v_kayit.teknisyen_id IS NULL THEN
        RAISE EXCEPTION 'İncelemeye başlamadan önce kayda bir teknisyen atanmalıdır.';
    END IF;

    PERFORM set_config('app.kullanici_id', coalesce(p_kullanici_id::text, ''), TRUE);

    UPDATE servis_kayitlari SET durum_id = p_yeni_durum WHERE servis_id = p_servis_id;
END;
$$;

-- ------------------------------------------------------------
-- PROSEDÜR 3: Servis kaydına işlem ve ücret ekler, sıradaki işlem numarasını verir.
-- ------------------------------------------------------------
DROP PROCEDURE IF EXISTS sp_islem_ekle;
CREATE PROCEDURE sp_islem_ekle(
    IN p_servis_id  INTEGER,
    IN p_aciklama   TEXT,
    IN p_ucret      NUMERIC)
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
    v_no SMALLINT;
BEGIN
    -- Satır kilidi, iki kullanıcının aynı işlem numarasını almasını önler
    PERFORM 1 FROM servis_kayitlari WHERE servis_id = p_servis_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Servis kaydı bulunamadı.';
    END IF;

    SELECT coalesce(max(islem_no), 0) + 1 INTO v_no
      FROM servis_islemleri WHERE servis_id = p_servis_id;

    INSERT INTO servis_islemleri (servis_id, islem_no, islem_aciklamasi, ucret)
    VALUES (p_servis_id, v_no, btrim(p_aciklama), p_ucret);
END;
$$;

-- ------------------------------------------------------------
-- TETİKLEYİCİ 1: Durum değişikliğini durum_gecmisi tablosuna yazar.
-- ------------------------------------------------------------
CREATE OR REPLACE FUNCTION fn_durum_gecmisi_yaz() RETURNS TRIGGER
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
    v_eski SMALLINT := NULL;
BEGIN
    IF TG_OP = 'UPDATE' THEN
        IF NEW.durum_id = OLD.durum_id THEN
            RETURN NULL;
        END IF;
        v_eski := OLD.durum_id;
    END IF;

    INSERT INTO durum_gecmisi (servis_id, gecmis_no, eski_durum_id, yeni_durum_id, kullanici_id)
    SELECT NEW.servis_id, coalesce(max(gecmis_no), 0) + 1, v_eski, NEW.durum_id,
           nullif(current_setting('app.kullanici_id', TRUE), '')::INTEGER
      FROM durum_gecmisi WHERE servis_id = NEW.servis_id;
    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS trg_durum_gecmisi ON servis_kayitlari;
CREATE TRIGGER trg_durum_gecmisi
AFTER INSERT OR UPDATE OF durum_id ON servis_kayitlari
FOR EACH ROW EXECUTE FUNCTION fn_durum_gecmisi_yaz();

-- ------------------------------------------------------------
-- TETİKLEYİCİ 2: Kayda yalnızca "Teknisyen" rolündeki personel atanabilir.
-- ------------------------------------------------------------
CREATE OR REPLACE FUNCTION fn_teknisyen_kontrol() RETURNS TRIGGER
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.teknisyen_id IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM personeller p JOIN kullanicilar k USING (kullanici_id)
         WHERE p.personel_id = NEW.teknisyen_id AND k.rol_id = 3) THEN
        RAISE EXCEPTION 'Servis kaydına yalnızca teknisyen rolündeki personel atanabilir.';
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_teknisyen_kontrol ON servis_kayitlari;
CREATE TRIGGER trg_teknisyen_kontrol
BEFORE INSERT OR UPDATE OF teknisyen_id ON servis_kayitlari
FOR EACH ROW EXECUTE FUNCTION fn_teknisyen_kontrol();

-- ------------------------------------------------------------
-- TETİKLEYİCİ 3: Teslim edilmiş kaydın işlem ve ücretleri değiştirilemez.
-- ------------------------------------------------------------
CREATE OR REPLACE FUNCTION fn_islem_koru() RETURNS TRIGGER
LANGUAGE plpgsql AS $$
DECLARE
    v_servis INTEGER := CASE WHEN TG_OP = 'DELETE' THEN OLD.servis_id ELSE NEW.servis_id END;
BEGIN
    IF EXISTS (SELECT 1 FROM servis_kayitlari WHERE servis_id = v_servis AND durum_id = 5) THEN
        RAISE EXCEPTION 'Teslim edilmiş kaydın işlemleri değiştirilemez.';
    END IF;
    RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
END;
$$;

DROP TRIGGER IF EXISTS trg_islem_koru ON servis_islemleri;
CREATE TRIGGER trg_islem_koru
BEFORE INSERT OR UPDATE OR DELETE ON servis_islemleri
FOR EACH ROW EXECUTE FUNCTION fn_islem_koru();
