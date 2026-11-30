package run.teraya.backgroundgeolocation;

import android.content.ContentValues;
import android.content.Context;
import android.content.ContextWrapper;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Local SQLite storage: one session row and its positions. The file lives in the app's
 * "no backup" directory, so it is never part of the Android cloud backup or device transfer.
 * Nothing in this class deletes positions except {@link #clear()}.
 */
final class LocationStore extends SQLiteOpenHelper implements LocationRepository {

    static final String FILE_NAME = "teraya_bg_geolocation.db";
    private static final int VERSION = 1;

    /** One page of positions. */
    static final class Page {

        final List<StoredLocation> locations;
        final boolean hasMore;

        Page(List<StoredLocation> locations, boolean hasMore) {
            this.locations = locations;
            this.hasMore = hasMore;
        }
    }

    /**
     * Android's default corruption handler deletes the database file. Positions are never deleted
     * by the plugin, so the corrupt file is renamed and kept, and a fresh database is created.
     */
    private static final class KeepCorruptFile implements DatabaseErrorHandler {

        @Override
        public void onCorruption(SQLiteDatabase db) {
            String path = db.getPath();
            try {
                db.close();
            } catch (RuntimeException ignored) {
                // already closed
            }
            if (path != null && !":memory:".equals(path)) {
                File file = new File(path);
                String suffix = ".corrupt-" + System.currentTimeMillis();
                for (String extra : new String[] { "", "-wal", "-shm", "-journal" }) {
                    File part = new File(path + extra);
                    if (part.exists()) {
                        part.renameTo(new File(path + extra + suffix));
                    }
                }
            }
        }
    }

    private static LocationStore shared;

    /** The store of the app (one connection per process). */
    static synchronized LocationStore get(Context context) {
        if (shared == null) {
            shared = new LocationStore(context.getApplicationContext(), FILE_NAME);
        }
        return shared;
    }

    /** @param name file name, created in the app's "no backup" directory */
    LocationStore(Context context, String name) {
        super(new NoBackupContext(context), name, null, VERSION, new KeepCorruptFile());
    }

    /**
     * Puts the database in the "no backup" directory, which Android excludes from cloud backup
     * and device transfer. SQLiteOpenHelper only takes a bare file name, and which Context method
     * it calls to open it depends on the Android version, so both are redirected.
     */
    private static final class NoBackupContext extends ContextWrapper {

        NoBackupContext(Context base) {
            super(base);
        }

        @Override
        public File getDatabasePath(String name) {
            return new File(getNoBackupFilesDir(), name);
        }

        @Override
        public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory) {
            return openOrCreateDatabase(name, mode, factory, null);
        }

        @Override
        public SQLiteDatabase openOrCreateDatabase(
            String name,
            int mode,
            SQLiteDatabase.CursorFactory factory,
            DatabaseErrorHandler errorHandler
        ) {
            return SQLiteDatabase.openDatabase(
                getDatabasePath(name).getPath(),
                factory,
                SQLiteDatabase.CREATE_IF_NECESSARY,
                errorHandler != null ? errorHandler : new KeepCorruptFile()
            );
        }
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(
            "CREATE TABLE session (id INTEGER PRIMARY KEY CHECK (id = 1), session_id TEXT NOT NULL, state TEXT NOT NULL," +
                " started_at INTEGER NOT NULL, stopped_at INTEGER, stop_reason TEXT, discarded_count INTEGER NOT NULL DEFAULT 0," +
                " title TEXT NOT NULL, text TEXT NOT NULL, stop_label TEXT NOT NULL, small_icon TEXT, channel_name TEXT NOT NULL," +
                " channel_description TEXT, min_interval_ms INTEGER NOT NULL, min_distance_m REAL NOT NULL," +
                " gap_threshold_ms INTEGER NOT NULL, max_accuracy_m REAL, max_stored INTEGER NOT NULL)"
        );
        db.execSQL(
            "CREATE TABLE location (seq INTEGER PRIMARY KEY AUTOINCREMENT, session_id TEXT NOT NULL, segment INTEGER NOT NULL," +
                " time INTEGER NOT NULL, elapsed_ms INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL," +
                " accuracy REAL NOT NULL, altitude REAL, speed REAL, bearing REAL, is_mock INTEGER)"
        );
        db.execSQL("CREATE INDEX location_session_seq ON location (session_id, seq)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the first schema. A future migration must keep the stored positions.
    }

    /** The stored session, or null when there is none (idle). */
    synchronized SessionInfo getSession() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM session WHERE id = 1", null)) {
            if (!c.moveToFirst()) {
                return null;
            }
            StartConfig config = new StartConfig(
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("text")),
                c.getString(c.getColumnIndexOrThrow("stop_label")),
                stringOrNull(c, "small_icon"),
                c.getString(c.getColumnIndexOrThrow("channel_name")),
                stringOrNull(c, "channel_description"),
                c.getLong(c.getColumnIndexOrThrow("min_interval_ms")),
                c.getDouble(c.getColumnIndexOrThrow("min_distance_m")),
                c.getLong(c.getColumnIndexOrThrow("gap_threshold_ms")),
                doubleOrNull(c, "max_accuracy_m"),
                c.getInt(c.getColumnIndexOrThrow("max_stored"))
            );
            int stoppedIndex = c.getColumnIndexOrThrow("stopped_at");
            return new SessionInfo(
                c.getString(c.getColumnIndexOrThrow("session_id")),
                c.getString(c.getColumnIndexOrThrow("state")),
                c.getLong(c.getColumnIndexOrThrow("started_at")),
                c.isNull(stoppedIndex) ? null : c.getLong(stoppedIndex),
                stringOrNull(c, "stop_reason"),
                c.getInt(c.getColumnIndexOrThrow("discarded_count")),
                config
            );
        } catch (SQLiteException e) {
            throw new StorageException("Cannot read the session", e);
        }
    }

    /** Creates the running session. Fails when a session is already stored. */
    synchronized void createSession(String sessionId, long startedAt, StartConfig config) {
        ContentValues v = new ContentValues();
        v.put("id", 1);
        v.put("session_id", sessionId);
        v.put("state", SessionInfo.RUNNING);
        v.put("started_at", startedAt);
        v.put("discarded_count", 0);
        v.put("title", config.title);
        v.put("text", config.text);
        v.put("stop_label", config.stopActionLabel);
        v.put("small_icon", config.smallIcon);
        v.put("channel_name", config.channelName);
        v.put("channel_description", config.channelDescription);
        v.put("min_interval_ms", config.minIntervalMs);
        v.put("min_distance_m", config.minDistanceMeters);
        v.put("gap_threshold_ms", config.gapThresholdMs);
        v.put("max_accuracy_m", config.maxAccuracyMeters);
        v.put("max_stored", config.maxStoredLocations);
        try {
            if (getWritableDatabase().insert("session", null, v) == -1) {
                throw new StorageException("A session is already stored", null);
            }
        } catch (SQLiteException e) {
            throw new StorageException("Cannot create the session", e);
        }
    }

    /** Marks the running session as stopped (reason null = interrupted is not used here). */
    synchronized void markStopped(String sessionId, String reason, long stoppedAt, int discardedCount) {
        update(sessionId, SessionInfo.STOPPED, reason, stoppedAt, discardedCount);
    }

    /** Marks the running session as interrupted (the process ended without a stop). */
    synchronized void markInterrupted(String sessionId) {
        update(sessionId, SessionInfo.INTERRUPTED, null, null, null);
    }

    synchronized void saveDiscardedCount(String sessionId, int discardedCount) {
        ContentValues v = new ContentValues();
        v.put("discarded_count", discardedCount);
        try {
            getWritableDatabase().update("session", v, "session_id = ? AND state = ?", new String[] { sessionId, SessionInfo.RUNNING });
        } catch (SQLiteException e) {
            // Best effort: the counter is informative only.
        }
    }

    private void update(String sessionId, String state, String reason, Long stoppedAt, Integer discardedCount) {
        ContentValues v = new ContentValues();
        v.put("state", state);
        v.put("stop_reason", reason);
        v.put("stopped_at", stoppedAt);
        if (discardedCount != null) {
            v.put("discarded_count", discardedCount);
        }
        try {
            getWritableDatabase().update("session", v, "session_id = ? AND state = ?", new String[] { sessionId, SessionInfo.RUNNING });
        } catch (SQLiteException e) {
            throw new StorageException("Cannot update the session", e);
        }
    }

    @Override
    public synchronized long insert(String sessionId, int segment, Fix fix) {
        ContentValues v = new ContentValues();
        v.put("session_id", sessionId);
        v.put("segment", segment);
        v.put("time", fix.time);
        v.put("elapsed_ms", fix.elapsedRealtimeMs);
        v.put("latitude", fix.latitude);
        v.put("longitude", fix.longitude);
        v.put("accuracy", fix.accuracy);
        v.put("altitude", fix.altitude);
        v.put("speed", fix.speed);
        v.put("bearing", fix.bearing);
        v.put("is_mock", fix.isMock == null ? null : fix.isMock ? 1 : 0);
        try {
            long seq = getWritableDatabase().insertOrThrow("location", null, v);
            if (seq == -1) {
                throw new StorageException("Insert failed", null);
            }
            return seq;
        } catch (SQLiteException e) {
            throw new StorageException("Cannot store the position", e);
        }
    }

    synchronized int count(String sessionId) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM location WHERE session_id = ?", new String[] { sessionId })) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (SQLiteException e) {
            throw new StorageException("Cannot count the positions", e);
        }
    }

    /** Time of the last stored position of the session, or null. */
    synchronized Long lastLocationTime(String sessionId) {
        try (
            Cursor c = getReadableDatabase().rawQuery(
                "SELECT time FROM location WHERE session_id = ? ORDER BY seq DESC LIMIT 1",
                new String[] { sessionId }
            )
        ) {
            return c.moveToFirst() ? c.getLong(0) : null;
        } catch (SQLiteException e) {
            throw new StorageException("Cannot read the last position", e);
        }
    }

    /** Positions with seq greater than {@code after}, in order, at most {@code limit}. */
    synchronized Page query(String sessionId, long after, int limit) {
        List<StoredLocation> out = new ArrayList<>();
        boolean hasMore = false;
        try (
            Cursor c = getReadableDatabase().rawQuery(
                "SELECT seq, segment, time, elapsed_ms, latitude, longitude, accuracy, altitude, speed, bearing, is_mock" +
                    " FROM location WHERE session_id = ? AND seq > ? ORDER BY seq ASC LIMIT ?",
                new String[] { sessionId, Long.toString(after), Integer.toString(limit + 1) }
            )
        ) {
            while (c.moveToNext()) {
                if (out.size() == limit) {
                    hasMore = true;
                    break;
                }
                Fix fix = new Fix(
                    c.getLong(2),
                    c.getLong(3),
                    c.getDouble(4),
                    c.getDouble(5),
                    c.getDouble(6),
                    c.isNull(7) ? null : c.getDouble(7),
                    c.isNull(8) ? null : c.getDouble(8),
                    c.isNull(9) ? null : c.getDouble(9),
                    c.isNull(10) ? null : c.getInt(10) != 0
                );
                out.add(new StoredLocation(c.getLong(0), sessionId, c.getInt(1), fix));
            }
        } catch (SQLiteException e) {
            throw new StorageException("Cannot read the positions", e);
        }
        return new Page(out, hasMore);
    }

    /**
     * Deletes the session and all its positions. The only deletion in the plugin. The sequence
     * counter is kept, so a sequence number is never reused.
     */
    synchronized void clear() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("location", null, null);
            db.delete("session", null, null);
            db.setTransactionSuccessful();
        } catch (SQLiteException e) {
            throw new StorageException("Cannot clear the data", e);
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Undoes a start() that never reached the service: removes the session row of a session that
     * has recorded nothing. Never touches stored positions.
     */
    synchronized void abortStart(String sessionId) {
        try {
            getWritableDatabase().execSQL(
                "DELETE FROM session WHERE session_id = ? AND NOT EXISTS (SELECT 1 FROM location WHERE session_id = ?)",
                new String[] { sessionId, sessionId }
            );
        } catch (SQLiteException e) {
            throw new StorageException("Cannot abort the start", e);
        }
    }

    private static String stringOrNull(Cursor c, String column) {
        int i = c.getColumnIndexOrThrow(column);
        return c.isNull(i) ? null : c.getString(i);
    }

    private static Double doubleOrNull(Cursor c, String column) {
        int i = c.getColumnIndexOrThrow(column);
        return c.isNull(i) ? null : c.getDouble(i);
    }
}
