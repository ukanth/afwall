package dev.ukanth.ufirewall.log;

import com.raizlabs.android.dbflow.annotation.Database;
import com.raizlabs.android.dbflow.annotation.Migration;
import com.raizlabs.android.dbflow.sql.SQLiteType;
import com.raizlabs.android.dbflow.sql.migration.AlterTableMigration;
import com.raizlabs.android.dbflow.sql.migration.BaseMigration;
import com.raizlabs.android.dbflow.structure.database.DatabaseWrapper;

import androidx.annotation.NonNull;

/**
 * Created by ukanth on 17/1/16.
 */

@Database(name = LogDatabase.NAME, version = LogDatabase.VERSION)
public class LogDatabase {

    public static final String NAME = "Logs";

    public static final int VERSION = 3;

    /**
     * The app list and log screens look entries up by uid (newest first); without an index each
     * lookup reads the whole table (#1524). DBFlow also runs migrations when it creates the
     * database, so new installs get the index too.
     */
    @Migration(version = 3, database = LogDatabase.class)
    public static class Migration3 extends BaseMigration {
        @Override
        public void migrate(@NonNull DatabaseWrapper database) {
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_LogData_uid_timestamp` ON `LogData` (`uid`, `timestamp`)");
        }
    }

    @Migration(version = 2, database = LogDatabase.class)
    public static class Migration2 extends AlterTableMigration<LogData> {


        public Migration2(Class<LogData> table) {
            super(table);
        }

        @Override
        public void onPreMigrate() {
            addColumn(SQLiteType.TEXT, "hostname");
            addColumn(SQLiteType.INTEGER, "type");
        }
    }
}