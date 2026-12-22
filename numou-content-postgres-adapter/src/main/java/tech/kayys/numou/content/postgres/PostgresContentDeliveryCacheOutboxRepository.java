package tech.kayys.numou.content.postgres;

import tech.kayys.numou.content.domain.TenantId;
import tech.kayys.numou.content.spi.ContentDeliveryCacheEvent;
import tech.kayys.numou.content.spi.ContentDeliveryCacheOutboxRepository;
import javax.sql.DataSource;
import java.sql.*;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

public final class PostgresContentDeliveryCacheOutboxRepository implements ContentDeliveryCacheOutboxRepository {
    private final DataSource dataSource;
    public PostgresContentDeliveryCacheOutboxRepository(DataSource dataSource){this.dataSource=Objects.requireNonNull(dataSource);}
    @Override public List<ContentDeliveryCacheEvent> claim(TenantId tenant,UUID worker,Instant now,Duration lease,int limit){
        Objects.requireNonNull(tenant);Objects.requireNonNull(worker);Objects.requireNonNull(now);Objects.requireNonNull(lease);
        if(lease.isZero()||lease.isNegative()||limit<1||limit>500)throw new IllegalArgumentException("Invalid cache outbox lease or batch limit");
        String sql="""
            WITH candidates AS (
                SELECT tenant_id,event_id FROM content_delivery_cache_outbox
                 WHERE tenant_id=? AND delivered_at IS NULL AND dead_lettered_at IS NULL AND attempts < 10 AND available_at<=?
                   AND (lease_until IS NULL OR lease_until<=?)
                 ORDER BY available_at,created_at,event_id
                 FOR UPDATE SKIP LOCKED LIMIT ?
            )
            UPDATE content_delivery_cache_outbox event
               SET lease_owner=?,lease_until=?
              FROM candidates
             WHERE event.tenant_id=candidates.tenant_id AND event.event_id=candidates.event_id
            RETURNING event.event_id,event.content_id,event.old_slug,event.new_slug,
                      event.old_revision_number,event.new_revision_number,event.reason,event.created_at,
                      event.site_id,event.locale_tag
            """;
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setObject(1,tenant.value());p.setTimestamp(2,Timestamp.from(now));p.setTimestamp(3,Timestamp.from(now));
            p.setInt(4,limit);p.setObject(5,worker);p.setTimestamp(6,Timestamp.from(now.plus(lease)));
            List<ContentDeliveryCacheEvent> events=new ArrayList<>();
            try(ResultSet r=p.executeQuery()){while(r.next())events.add(new ContentDeliveryCacheEvent(
                r.getObject(1,UUID.class),r.getObject(2,UUID.class).toString(),r.getString(3),r.getString(4),
                (Integer)r.getObject(5),(Integer)r.getObject(6),r.getString(7),r.getTimestamp(8).toInstant(),
                r.getObject(9,UUID.class),r.getString(10)));}
            return List.copyOf(events);
        }catch(SQLException e){throw failure("claim cache invalidation events",e);}
    }
    @Override public boolean markDelivered(TenantId tenant,UUID event,UUID worker,Instant at){
        String sql="UPDATE content_delivery_cache_outbox SET delivered_at=?,lease_owner=NULL,lease_until=NULL WHERE tenant_id=? AND event_id=? AND lease_owner=? AND delivered_at IS NULL";
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setTimestamp(1,Timestamp.from(at));p.setObject(2,tenant.value());p.setObject(3,event);p.setObject(4,worker);return p.executeUpdate()==1;
        }catch(SQLException e){throw failure("acknowledge cache invalidation event",e);}
    }
    @Override public boolean retry(TenantId tenant,UUID event,UUID worker,Instant available,String error){
        String sql="UPDATE content_delivery_cache_outbox SET attempts=attempts+1,available_at=?,last_error=?,dead_lettered_at=CASE WHEN attempts+1>=10 THEN clock_timestamp() ELSE NULL END,lease_owner=NULL,lease_until=NULL WHERE tenant_id=? AND event_id=? AND lease_owner=? AND delivered_at IS NULL AND dead_lettered_at IS NULL";
        String safe=error==null?"delivery failed":error.substring(0,Math.min(error.length(),2000));
        try(Connection c=dataSource.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setTimestamp(1,Timestamp.from(available));p.setString(2,safe);p.setObject(3,tenant.value());p.setObject(4,event);p.setObject(5,worker);return p.executeUpdate()==1;
        }catch(SQLException e){throw failure("retry cache invalidation event",e);}
    }
    private IllegalStateException failure(String op,SQLException e){return new IllegalStateException("Unable to "+op+" (SQLState="+e.getSQLState()+")",e);}
}
