package com.sosodo.convenientauthenticator

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "groups")
internal data class GroupEntity(@PrimaryKey val name: String)

@Entity(
    tableName = "entries",
    foreignKeys = [ForeignKey(GroupEntity::class, ["name"], ["groupName"])],
    indices = [Index("groupName")],
)
internal data class EntryEntity(
    @PrimaryKey val id: String,
    val issuer: String,
    val username: String,
    val groupName: String,
    val period: Int,
    val digits: Int,
    val algorithm: String,
    val encryptedSecret: ByteArray?,
    val remote: Boolean,
    @ColumnInfo(defaultValue = "0") val lastSync: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as EntryEntity

        if (period != other.period) return false
        if (digits != other.digits) return false
        if (remote != other.remote) return false
        if (lastSync != other.lastSync) return false
        if (id != other.id) return false
        if (issuer != other.issuer) return false
        if (username != other.username) return false
        if (groupName != other.groupName) return false
        if (algorithm != other.algorithm) return false
        if (!encryptedSecret.contentEquals(other.encryptedSecret)) return false

        return true
    }

    override fun hashCode(): Int {
        var result = period
        result = 31 * result + digits
        result = 31 * result + remote.hashCode()
        result = 31 * result + lastSync.hashCode()
        result = 31 * result + id.hashCode()
        result = 31 * result + issuer.hashCode()
        result = 31 * result + username.hashCode()
        result = 31 * result + groupName.hashCode()
        result = 31 * result + algorithm.hashCode()
        result = 31 * result + (encryptedSecret?.contentHashCode() ?: 0)
        return result
    }
}

internal data class GroupedEntry(
    @Embedded val entry: EntryEntity,
    @Relation(parentColumn = "groupName", entityColumn = "name") val group: GroupEntity,
)

@Dao
internal abstract class EntryDao {
    @Transaction
    @Query("SELECT * FROM entries ORDER BY remote, rowid")
    abstract fun observe(): Flow<List<GroupedEntry>>

    @Upsert
    protected abstract suspend fun saveGroups(groups: List<GroupEntity>)

    @Upsert
    protected abstract suspend fun saveEntries(entries: List<EntryEntity>)

    @Transaction
    open suspend fun save(rows: List<EntryEntity>) {
        saveGroups(rows.map { GroupEntity(it.groupName) }.distinct())
        saveEntries(rows)
    }
}

@Database(entities = [GroupEntity::class, EntryEntity::class], version = 2, exportSchema = false)
internal abstract class AuthenticatorDatabase : RoomDatabase() {
    abstract fun entries(): EntryDao

    companion object {
        private val migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN lastSync INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val examples = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                createExampleEntries().forEach {
                    db.execSQL("INSERT OR IGNORE INTO groups(name) VALUES (?)", arrayOf(it.group))
                    db.execSQL(
                        """INSERT INTO entries(id,issuer,username,groupName,period,digits,algorithm,remote)
                           VALUES (?,?,?,?,30,6,'SHA1',0)""",
                        arrayOf(it.uuid.toString(), it.issuer, it.username, it.group)
                    )
                }
            }
        }

        @Volatile
        private var instance: AuthenticatorDatabase? = null

        fun open(context: Context): AuthenticatorDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AuthenticatorDatabase::class.java, "authenticator.db"
            ).addCallback(examples).addMigrations(migration).build().also { instance = it }
        }
    }
}
