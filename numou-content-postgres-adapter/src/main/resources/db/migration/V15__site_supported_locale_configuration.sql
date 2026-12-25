-- M17: distinguish supported site locales from revision translations and publication routes.
CREATE TABLE content_site_locale (
 tenant_id UUID NOT NULL, site_id UUID NOT NULL, locale_tag VARCHAR(35) NOT NULL,
 active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMPTZ NOT NULL, updated_at TIMESTAMPTZ NOT NULL,
 PRIMARY KEY (tenant_id,site_id,locale_tag),
 CONSTRAINT fk_content_site_locale_site FOREIGN KEY (tenant_id,site_id)
  REFERENCES content_site(tenant_id,site_id) ON DELETE RESTRICT,
 CONSTRAINT ck_content_site_locale_normalized CHECK (locale_tag=lower(locale_tag) AND locale_tag ~ '^[a-z0-9]{2,8}(-[a-z0-9]{1,8})*$'),
 CONSTRAINT ck_content_site_locale_updated CHECK (updated_at>=created_at)
);
INSERT INTO content_site_locale(tenant_id,site_id,locale_tag,active,created_at,updated_at)
 SELECT tenant_id,site_id,default_locale,TRUE,created_at,updated_at FROM content_site
 ON CONFLICT(tenant_id,site_id,locale_tag) DO NOTHING;
CREATE INDEX ix_content_site_locale_active ON content_site_locale(tenant_id,site_id,locale_tag) WHERE active=TRUE;
CREATE FUNCTION seed_content_site_default_locale() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 INSERT INTO content_site_locale(tenant_id,site_id,locale_tag,active,created_at,updated_at)
 VALUES(NEW.tenant_id,NEW.site_id,NEW.default_locale,TRUE,NEW.created_at,NEW.updated_at)
 ON CONFLICT(tenant_id,site_id,locale_tag) DO NOTHING;
 RETURN NEW;
END; $$;
CREATE TRIGGER trg_content_site_seed_default_locale AFTER INSERT ON content_site
 FOR EACH ROW EXECUTE FUNCTION seed_content_site_default_locale();
CREATE FUNCTION guard_content_site_default_locale() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF NEW.default_locale IS DISTINCT FROM OLD.default_locale AND NOT EXISTS(
  SELECT 1 FROM content_site_locale l WHERE l.tenant_id=NEW.tenant_id AND l.site_id=NEW.site_id
   AND l.locale_tag=NEW.default_locale AND l.active=TRUE) THEN
  RAISE EXCEPTION 'site default locale must be enabled';
 END IF;
 RETURN NEW;
END; $$;
CREATE TRIGGER trg_content_site_default_locale BEFORE UPDATE OF default_locale ON content_site
 FOR EACH ROW EXECUTE FUNCTION guard_content_site_default_locale();
CREATE FUNCTION guard_content_site_locale_retirement() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE current_default VARCHAR(35);
BEGIN
 IF OLD.active=TRUE AND NEW.active=FALSE THEN
  SELECT default_locale INTO current_default FROM content_site
   WHERE tenant_id=OLD.tenant_id AND site_id=OLD.site_id FOR UPDATE;
  IF current_default=OLD.locale_tag THEN RAISE EXCEPTION 'cannot retire the site default locale'; END IF;
  IF EXISTS(SELECT 1 FROM content_publication_target p WHERE p.tenant_id=OLD.tenant_id
    AND p.site_id=OLD.site_id AND p.locale_tag=OLD.locale_tag) THEN
   RAISE EXCEPTION 'cannot retire a locale with publication targets';
  END IF;
 END IF;
 IF NEW.tenant_id<>OLD.tenant_id OR NEW.site_id<>OLD.site_id OR NEW.locale_tag<>OLD.locale_tag
   OR NEW.created_at<>OLD.created_at THEN RAISE EXCEPTION 'site locale identity is immutable'; END IF;
 IF NEW.updated_at<OLD.updated_at THEN RAISE EXCEPTION 'site locale updated_at cannot move backwards'; END IF;
 RETURN NEW;
END; $$;
CREATE TRIGGER trg_content_site_locale_lifecycle BEFORE UPDATE ON content_site_locale
 FOR EACH ROW EXECUTE FUNCTION guard_content_site_locale_retirement();
CREATE FUNCTION reject_content_site_locale_delete() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'site locale rows are retained; retire instead'; END; $$;
CREATE TRIGGER trg_content_site_locale_no_delete BEFORE DELETE ON content_site_locale
 FOR EACH ROW EXECUTE FUNCTION reject_content_site_locale_delete();
CREATE FUNCTION guard_content_publication_target_locale() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE site_active BOOLEAN;
BEGIN
 SELECT active INTO site_active FROM content_site WHERE tenant_id=NEW.tenant_id
  AND site_id=NEW.site_id FOR UPDATE;
 IF site_active IS DISTINCT FROM TRUE THEN RAISE EXCEPTION 'publication target requires an active site'; END IF;
 IF NOT EXISTS(SELECT 1 FROM content_site_locale l WHERE l.tenant_id=NEW.tenant_id
  AND l.site_id=NEW.site_id AND l.locale_tag=NEW.locale_tag AND l.active=TRUE) THEN
  RAISE EXCEPTION 'publication target locale is not enabled for site';
 END IF;
 RETURN NEW;
END; $$;
CREATE TRIGGER trg_content_publication_target_locale
 BEFORE INSERT OR UPDATE OF tenant_id,site_id,locale_tag ON content_publication_target
 FOR EACH ROW EXECUTE FUNCTION guard_content_publication_target_locale();
