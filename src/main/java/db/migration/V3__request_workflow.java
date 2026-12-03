package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Preserve V1/V2 checksums; locate V1's unnamed status check on PostgreSQL/H2. */
public class V3__request_workflow extends BaseJavaMigration {
    @Override public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        List<String> checks = new ArrayList<>();
        try (PreparedStatement query = connection.prepareStatement("""
            SELECT tc.constraint_name FROM information_schema.table_constraints tc
            JOIN information_schema.check_constraints cc
              ON tc.constraint_catalog = cc.constraint_catalog
             AND tc.constraint_schema = cc.constraint_schema
             AND tc.constraint_name = cc.constraint_name
            WHERE lower(tc.table_name) = 'change_requests'
              AND lower(tc.table_schema) = lower(?)
              AND tc.constraint_type = 'CHECK'
              AND lower(cc.check_clause) LIKE '%status%'
              AND lower(cc.check_clause) LIKE '%pending%'
            """)) {
            query.setString(1, connection.getSchema());
            try (ResultSet result = query.executeQuery()) {
                while (result.next()) checks.add(result.getString(1));
            }
        }
        if (checks.isEmpty()) throw new SQLException("Expected the V1 request status constraint");
        try (Statement statement = connection.createStatement()) {
            for (String name : checks) {
                statement.execute("ALTER TABLE change_requests DROP CONSTRAINT \"" + name.replace("\"", "\"\"") + "\"");
            }
            statement.execute("ALTER TABLE change_requests ADD CONSTRAINT ck_request_workflow_status CHECK (status IN ('PENDING', 'NEEDS_REVISION', 'APPROVED', 'CANCELLED'))");
            statement.execute("ALTER TABLE change_requests ADD COLUMN claimed_by VARCHAR(64) REFERENCES users(id)");
            statement.execute("ALTER TABLE change_requests ADD COLUMN claimed_at TIMESTAMP WITH TIME ZONE");
            statement.execute("ALTER TABLE request_events ADD COLUMN from_status VARCHAR(32)");
            statement.execute("ALTER TABLE request_events ADD COLUMN to_status VARCHAR(32)");
            statement.execute("ALTER TABLE request_events ADD COLUMN event_sequence BIGINT NOT NULL DEFAULT 0");
            statement.execute("CREATE INDEX idx_request_event_history ON request_events(request_id, event_sequence, created_at, id)");
            statement.execute("ALTER TABLE notifications ALTER COLUMN room_change_id DROP NOT NULL");
            statement.execute("ALTER TABLE notifications ADD COLUMN request_id VARCHAR(64) REFERENCES change_requests(id)");
            statement.execute("ALTER TABLE notifications ADD CONSTRAINT ck_notification_target CHECK (room_change_id IS NOT NULL OR request_id IS NOT NULL)");
        }
    }
}
