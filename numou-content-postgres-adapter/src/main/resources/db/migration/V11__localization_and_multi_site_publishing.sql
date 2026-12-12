-- M11: model sites, locale-specific immutable revision content, and publication targets.
-- A content entry may be published to many site/locale combinations. Existing M9
-- content_entry.public_slug remains the legacy/default public-delivery projection.

CREATE TABLE content_site (
    tenant_id UUID NOT NULL,
    site_id UUID NOT NULL,
    site_key VARCHAR(63) NOT NULL,
    display_name VARCHAR(200) NOT NULL,
    default_locale VARCHAR(35) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tenant_id, site_id),
    CONSTRAINT uq_content_site_tenant_key UNIQUE (tenant_id, site_key),
    CONSTRAINT ck_content_site_key CHECK (site_key ~ '^[a-z0-9][a-z0-9-]{0,62}$'),
    CONSTRAINT ck_content_site_default_locale CHECK (
        default_locale = lower(default_locale)
        AND default_locale ~ '^[a-z0-9]{2,8}(-[a-z0-9]{1,8})*$'
    )
);

-- A site may have several verified hostnames (custom domains and aliases).
-- Hostnames are globally unique so a request host resolves to exactly one tenant/site.
CREATE TABLE content_site_domain (
    tenant_id UUID NOT NULL,
    site_id UUID NOT NULL,
    hostname VARCHAR(253) NOT NULL,
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tenant_id, site_id, hostname),
    CONSTRAINT fk_content_site_domain_site FOREIGN KEY (tenant_id, site_id)
        REFERENCES content_site (tenant_id, site_id) ON DELETE RESTRICT,
    CONSTRAINT uq_content_site_domain_hostname UNIQUE (hostname),
    CONSTRAINT ck_content_site_domain_normalized CHECK (
        hostname = lower(hostname)
        AND hostname !~ '[^a-z0-9.-]'
        AND hostname !~ '(^\.|\.$|\.\.|^-|-$)'
    )
);

-- Translation payloads are immutable and bound to an existing immutable content revision.
-- Locale tags are stored in normalized lowercase BCP-47 form.
CREATE TABLE content_revision_translation (
    tenant_id UUID NOT NULL,
    content_id UUID NOT NULL,
    revision_number INTEGER NOT NULL,
    locale_tag VARCHAR(35) NOT NULL,
    title VARCHAR(500) NOT NULL,
    body TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tenant_id, content_id, revision_number, locale_tag),
    CONSTRAINT fk_content_translation_revision FOREIGN KEY (tenant_id, content_id, revision_number)
        REFERENCES content_revision (tenant_id, content_id, revision_number) ON DELETE RESTRICT,
    CONSTRAINT ck_content_translation_locale CHECK (
        locale_tag = lower(locale_tag)
        AND locale_tag ~ '^[a-z0-9]{2,8}(-[a-z0-9]{1,8})*$'
    )
);

-- Publication targets are independently addressable per site and locale.
-- The published revision is pinned; later edits cannot silently change public output.
CREATE TABLE content_publication_target (
    tenant_id UUID NOT NULL,
    content_id UUID NOT NULL,
    site_id UUID NOT NULL,
    locale_tag VARCHAR(35) NOT NULL,
    published_revision_number INTEGER NOT NULL,
    public_slug VARCHAR(500) NOT NULL,
    published_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tenant_id, content_id, site_id, locale_tag),
    CONSTRAINT fk_content_publication_target_entry FOREIGN KEY (tenant_id, content_id)
        REFERENCES content_entry (tenant_id, content_id) ON DELETE RESTRICT,
    CONSTRAINT fk_content_publication_target_site FOREIGN KEY (tenant_id, site_id)
        REFERENCES content_site (tenant_id, site_id) ON DELETE RESTRICT,
    CONSTRAINT fk_content_publication_target_revision FOREIGN KEY (tenant_id, content_id, published_revision_number)
        REFERENCES content_revision (tenant_id, content_id, revision_number) ON DELETE RESTRICT,
    CONSTRAINT ck_content_publication_target_locale CHECK (
        locale_tag = lower(locale_tag)
        AND locale_tag ~ '^[a-z0-9]{2,8}(-[a-z0-9]{1,8})*$'
    ),
    CONSTRAINT ck_content_publication_target_slug CHECK (
        length(public_slug) BETWEEN 1 AND 500
        AND public_slug = btrim(public_slug)
    )
);

CREATE UNIQUE INDEX uq_content_publication_target_route
    ON content_publication_target (tenant_id, site_id, locale_tag, public_slug);
CREATE INDEX ix_content_publication_target_listing
    ON content_publication_target (tenant_id, site_id, locale_tag, published_at DESC, content_id DESC);
CREATE INDEX ix_content_translation_locale
    ON content_revision_translation (tenant_id, locale_tag, content_id, revision_number DESC);

-- Extend preview grants with optional site/locale scope. NULL/NULL preserves the
-- existing tenant + exact-revision preview contract for non-site-specific previews.
ALTER TABLE content_preview_token
    ADD COLUMN site_id UUID,
    ADD COLUMN locale_tag VARCHAR(35),
    ADD CONSTRAINT fk_content_preview_token_site
        FOREIGN KEY (tenant_id, site_id) REFERENCES content_site (tenant_id, site_id) ON DELETE RESTRICT,
    ADD CONSTRAINT ck_content_preview_token_site_locale_pair
        CHECK ((site_id IS NULL) = (locale_tag IS NULL)),
    ADD CONSTRAINT ck_content_preview_token_locale
        CHECK (locale_tag IS NULL OR (
            locale_tag = lower(locale_tag)
            AND locale_tag ~ '^[a-z0-9]{2,8}(-[a-z0-9]{1,8})*$'
        ));

CREATE INDEX ix_content_preview_token_site_locale
    ON content_preview_token (tenant_id, site_id, locale_tag)
    WHERE site_id IS NOT NULL;

-- Prevent edits to published route identity. Moving a route is an explicit
-- delete/insert publication operation so cache consumers can invalidate both keys.
CREATE FUNCTION guard_content_publication_target_identity()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.tenant_id <> NEW.tenant_id
       OR OLD.content_id <> NEW.content_id
       OR OLD.site_id <> NEW.site_id
       OR OLD.locale_tag <> NEW.locale_tag
       OR OLD.published_revision_number <> NEW.published_revision_number
       OR OLD.public_slug <> NEW.public_slug
       OR OLD.published_at <> NEW.published_at THEN
        RAISE EXCEPTION 'published content target identity is immutable';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_content_publication_target_identity
    BEFORE UPDATE ON content_publication_target
    FOR EACH ROW EXECUTE FUNCTION guard_content_publication_target_identity();

-- Translation rows are immutable because they are part of an exact revision snapshot.
CREATE FUNCTION reject_content_revision_translation_mutation()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'content revision translations are immutable';
END;
$$;

CREATE TRIGGER trg_content_revision_translation_immutable
    BEFORE UPDATE OR DELETE ON content_revision_translation
    FOR EACH ROW EXECUTE FUNCTION reject_content_revision_translation_mutation();
