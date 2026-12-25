package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentSiteDomainAdministrationRepository;
import tech.kayys.numou.content.spi.DomainVerificationChallenge;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** PostgreSQL implementation; tenant and site are included in every operation. */
public final class PostgresContentSiteDomainAdministrationRepository
        implements ContentSiteDomainAdministrationRepository {
    private final DataSource dataSource;

    public PostgresContentSiteDomainAdministrationRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }

    @Override
    public boolean registerPending(TenantId tenantId, UUID siteId, String hostname, String digest,
            Instant expiresAt, Instant createdAt) {
        String sql = """
            INSERT INTO content_site_domain
                (tenant_id, site_id, hostname, verified_at, created_at, active,
                 verification_token_digest, verification_expires_at)
            VALUES (?, ?, ?, NULL, ?, TRUE, ?, ?)
            ON CONFLICT (hostname) DO NOTHING
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setObject(1, tenantId.value()); p.setObject(2, siteId); p.setString(3, hostname);
            p.setTimestamp(4, Timestamp.from(createdAt)); p.setString(5, digest);
            p.setTimestamp(6, Timestamp.from(expiresAt));
            return p.executeUpdate() == 1;
        } catch (SQLException e) {
            throw failure("register site domain", e);
        }
    }

    @Override
    public boolean rotatePending(TenantId tenantId, UUID siteId, String hostname, String digest,
            Instant expiresAt) {
        String sql = """
            UPDATE content_site_domain
               SET verification_token_digest = ?, verification_expires_at = ?
             WHERE tenant_id = ? AND site_id = ? AND hostname = ?
               AND active = TRUE AND verified_at IS NULL
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, digest); p.setTimestamp(2, Timestamp.from(expiresAt));
            p.setObject(3, tenantId.value()); p.setObject(4, siteId); p.setString(5, hostname);
            return p.executeUpdate() == 1;
        } catch (SQLException e) {
            throw failure("rotate site domain challenge", e);
        }
    }

    @Override
    public Optional<DomainVerificationChallenge> findPending(TenantId tenantId, UUID siteId,
            String hostname, Instant now) {
        String sql = """
            SELECT verification_token_digest, verification_expires_at
              FROM content_site_domain
             WHERE tenant_id = ? AND site_id = ? AND hostname = ?
               AND active = TRUE AND verified_at IS NULL
               AND verification_token_digest IS NOT NULL
               AND verification_expires_at > ?
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setObject(1, tenantId.value()); p.setObject(2, siteId); p.setString(3, hostname);
            p.setTimestamp(4, Timestamp.from(now));
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) return Optional.empty();
                return Optional.of(new DomainVerificationChallenge(r.getString(1),
                        r.getTimestamp(2).toInstant()));
            }
        } catch (SQLException e) {
            throw failure("read site domain challenge", e);
        }
    }

    @Override
    public boolean markVerified(TenantId tenantId, UUID siteId, String hostname,
            String expectedDigest, Instant verifiedAt) {
        String sql = """
            UPDATE content_site_domain
               SET verified_at = ?, verification_token_digest = NULL, verification_expires_at = NULL
             WHERE tenant_id = ? AND site_id = ? AND hostname = ? AND active = TRUE
               AND verified_at IS NULL AND verification_token_digest = ?
               AND verification_expires_at > ?
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setTimestamp(1, Timestamp.from(verifiedAt)); p.setObject(2, tenantId.value());
            p.setObject(3, siteId); p.setString(4, hostname); p.setString(5, expectedDigest);
            p.setTimestamp(6, Timestamp.from(verifiedAt));
            return p.executeUpdate() == 1;
        } catch (SQLException e) {
            throw failure("verify site domain", e);
        }
    }

    @Override
    public boolean deactivate(TenantId tenantId, UUID siteId, String hostname) {
        String sql = """
            UPDATE content_site_domain
               SET active = FALSE, verification_token_digest = NULL, verification_expires_at = NULL
             WHERE tenant_id = ? AND site_id = ? AND hostname = ? AND active = TRUE
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setObject(1, tenantId.value()); p.setObject(2, siteId); p.setString(3, hostname);
            return p.executeUpdate() == 1;
        } catch (SQLException e) {
            throw failure("deactivate site domain", e);
        }
    }

    private IllegalStateException failure(String operation, SQLException e) {
        return new IllegalStateException("Unable to " + operation + " (SQLState=" + e.getSQLState() + ")", e);
    }
}
