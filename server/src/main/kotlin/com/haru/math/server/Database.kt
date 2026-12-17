package com.haru.math.server

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.Connection
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.sql.DataSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface UserProgressStore {
    fun register(username: String, pin: String): AuthResult
    fun login(username: String, pin: String): AuthResult
    fun getProgress(token: String): ProgressRecord?
    fun saveProgress(token: String, xp: Int, streak: Int, completedLevels: List<String>): ProgressRecord?
    fun saveProgress(token: String, xp: Int, streak: Int, completedLevels: List<String>, learningNotes: String): ProgressRecord?

    /** Elimina una sesion y sus notas pedagogicas. */
    fun logout(token: String): Boolean = false

    /** Notas pedagogicas breves y no identificables. Los stores que no las soportan devuelven null. */
    fun getLearningNotes(token: String): String? = null

    /** Actualiza las notas pedagogicas. Los stores que no las soportan devuelven false. */
    fun updateLearningNotes(token: String, notes: String): Boolean = false

    /** Valida una sesion existente sin crear usuario. Devuelve el userId si es valid. */
    fun validateSession(token: String): Long? = null
}

data class AuthResult(val userId: Long, val username: String, val token: String)

@Serializable
data class ProgressRecord(
    val userId: Long,
    val username: String,
    val xp: Int,
    val streak: Int,
    val completedLevels: List<String>,
    val learningNotes: String = "",
)

class InMemoryUserProgressStore : UserProgressStore {
    private data class UserRow(
        val id: Long,
        val username: String,
        val pinHash: String,
        var xp: Int = 0,
        var streak: Int = 0,
        var completedLevels: List<String> = emptyList(),
        var learningNotes: String = "",
    )

    private data class SessionRow(
        val token: String,
        val userId: Long,
        val createdAt: Long = System.currentTimeMillis(),
    )

    private val usersByName = linkedMapOf<String, UserRow>()
    private val tokens = linkedMapOf<String, SessionRow>()
    private var nextId = 1L

    @Synchronized
    override fun register(username: String, pin: String): AuthResult {
        val normalized = normalizeUsername(username)
        require(isValidUsername(normalized) && isValidPin(pin)) { "credenciales invalidas" }
        require(usersByName[normalized] == null) { "nombre de usuario ya existe" }
        val user = UserRow(id = nextId++, username = normalized, pinHash = PinHashing.hash(pin))
        usersByName[normalized] = user
        val token = TokenCodec.issue(user.id)
        tokens[token] = SessionRow(token = token, userId = user.id)
        return AuthResult(userId = user.id, username = user.username, token = token)
    }

    @Synchronized
    override fun login(username: String, pin: String): AuthResult {
        val normalized = normalizeUsername(username)
        require(isValidUsername(normalized) && isValidPin(pin)) { "credenciales invalidas" }
        val existing = usersByName[normalized]
            ?: throw IllegalArgumentException("usuario no existe")
        require(PinHashing.verify(pin, existing.pinHash)) { "credenciales invalidas" }
        val token = TokenCodec.issue(existing.id)
        tokens[token] = SessionRow(token = token, userId = existing.id)
        return AuthResult(userId = existing.id, username = existing.username, token = token)
    }

    @Synchronized
    override fun validateSession(token: String): Long? {
        val session = tokens[token] ?: return null
        val expectedUserId = TokenCodec.userId(token) ?: return null
        if (session.userId != expectedUserId) return null
        return session.userId
    }

    @Synchronized
    override fun logout(token: String): Boolean {
        val removed = tokens.remove(token) != null
        return removed
    }

    @Synchronized
    override fun getProgress(token: String): ProgressRecord? {
        val user = userForToken(token) ?: return null
        return user.toRecord()
    }

    @Synchronized
    override fun saveProgress(token: String, xp: Int, streak: Int, completedLevels: List<String>): ProgressRecord? {
        return saveProgress(token, xp, streak, completedLevels, "")
    }

    @Synchronized
    override fun saveProgress(token: String, xp: Int, streak: Int, completedLevels: List<String>, learningNotes: String): ProgressRecord? {
        val user = userForToken(token) ?: return null
        user.xp = xp.coerceAtLeast(0)
        user.streak = streak.coerceAtLeast(0)
        user.completedLevels = sanitizeCompletedLevels(completedLevels)
        user.learningNotes = sanitizeLearningNotes(learningNotes)
        return user.toRecord()
    }

    @Synchronized
    override fun getLearningNotes(token: String): String? {
        val user = userForToken(token) ?: return null
        return sanitizeLearningNotes(user.learningNotes)
    }

    @Synchronized
    override fun updateLearningNotes(token: String, notes: String): Boolean {
        val user = userForToken(token) ?: return false
        user.learningNotes = sanitizeLearningNotes(notes)
        return true
    }

    private fun userForToken(token: String): UserRow? {
        val userId = TokenCodec.userId(token) ?: return null
        val stored = tokens[token] ?: return null
        if (stored.userId != userId) return null
        return usersByName.values.firstOrNull { it.id == userId }
    }

    private fun UserRow.toRecord(): ProgressRecord =
        ProgressRecord(userId = id, username = username, xp = xp, streak = streak, completedLevels = completedLevels, learningNotes = learningNotes)
}

class JdbcUserProgressStore(private val dataSource: DataSource) : UserProgressStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val tokens = linkedMapOf<String, Long>()

    fun initialize() {
        dataSource.connection.use { conn ->
            conn.autoCommit = true
            conn.createStatement().use { stmt ->
                stmt.execute(
                    """
                    CREATE TABLE IF NOT EXISTS users (
                        id BIGSERIAL PRIMARY KEY,
                        username VARCHAR(64) NOT NULL UNIQUE,
                        pin_hash VARCHAR(255) NOT NULL,
                        created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """.trimIndent(),
                )
                stmt.execute(
                    """
                    CREATE TABLE IF NOT EXISTS user_progress (
                        user_id BIGINT PRIMARY KEY REFERENCES users(id),
                        xp INT NOT NULL DEFAULT 0,
                        streak INT NOT NULL DEFAULT 0,
                        completed_levels_json TEXT NOT NULL DEFAULT '[]',
                        learning_notes TEXT NOT NULL DEFAULT '',
                        updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """.trimIndent(),
                )
                stmt.execute(
                    """
                    CREATE TABLE IF NOT EXISTS user_sessions (
                        token VARCHAR(128) PRIMARY KEY,
                        user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        expires_at TIMESTAMPTZ NOT NULL DEFAULT (CURRENT_TIMESTAMP + INTERVAL '7 days')
                    )
                    """.trimIndent(),
                )
                runCatching {
                    stmt.execute(
                        "ALTER TABLE user_progress ADD COLUMN IF NOT EXISTS learning_notes TEXT NOT NULL DEFAULT ''",
                    )
                }
            }
        }
    }

    override fun register(username: String, pin: String): AuthResult {
        val normalized = normalizeUsername(username)
        require(isValidUsername(normalized) && isValidPin(pin)) { "credenciales invalidas" }
        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                val existing = findUserByUsername(conn, normalized)
                if (existing != null) {
                    conn.rollback()
                    throw IllegalArgumentException("nombre de usuario ya existe")
                }
                val user = createUser(conn, normalized, pin)
                conn.commit()
                val token = TokenCodec.issue(user.id)
                synchronized(tokens) { tokens[token] = user.id }
                saveSessionToDb(token, user.id)
                return AuthResult(userId = user.id, username = user.username, token = token)
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }
    }

    override fun login(username: String, pin: String): AuthResult {
        val normalized = normalizeUsername(username)
        require(isValidUsername(normalized) && isValidPin(pin)) { "credenciales invalidas" }
        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                val existing = findUserByUsername(conn, normalized)
                    ?: throw IllegalArgumentException("usuario no existe")
                require(PinHashing.verify(pin, existing.pinHash)) { "credenciales invalidas" }
                ensureProgressRow(conn, existing.id)
                conn.commit()
                val token = TokenCodec.issue(existing.id)
                synchronized(tokens) { tokens[token] = existing.id }
                saveSessionToDb(token, existing.id)
                return AuthResult(userId = existing.id, username = existing.username, token = token)
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }
    }

    override fun validateSession(token: String): Long? {
        val cachedUserId = synchronized(tokens) { tokens[token] }
        val expectedUserId = TokenCodec.userId(token) ?: return null
        if (cachedUserId != null && cachedUserId != expectedUserId) return null
        dataSource.connection.use { conn ->
            conn.prepareStatement(
                "SELECT user_id FROM user_sessions WHERE token = ? AND expires_at > CURRENT_TIMESTAMP"
            ).use { ps ->
                ps.setString(1, token)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    val dbUserId = rs.getLong("user_id")
                    if (dbUserId != expectedUserId) return null
                    synchronized(tokens) { tokens[token] = dbUserId }
                    return dbUserId
                }
            }
        }
    }

    override fun logout(token: String): Boolean {
        val userId = TokenCodec.userId(token) ?: return false
        val removed = synchronized(tokens) { tokens.remove(token) } != null
        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                conn.prepareStatement("DELETE FROM user_sessions WHERE token = ?").use { ps ->
                    ps.setString(1, token)
                    ps.executeUpdate()
                }
                conn.commit()
            } catch (_: Exception) {
                conn.rollback()
            } finally {
                conn.autoCommit = true
            }
        }
        return removed
    }

    private fun saveSessionToDb(token: String, userId: Long) {
        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                conn.prepareStatement(
                    """
                    INSERT INTO user_sessions (token, user_id, expires_at)
                    VALUES (?, ?, CURRENT_TIMESTAMP + INTERVAL '7 days')
                    ON CONFLICT (token) DO UPDATE SET expires_at = CURRENT_TIMESTAMP + INTERVAL '7 days'
                    """.trimIndent(),
                ).use { ps ->
                    ps.setString(1, token)
                    ps.setLong(2, userId)
                    ps.executeUpdate()
                }
                conn.commit()
            } catch (_: Exception) {
                conn.rollback()
            } finally {
                conn.autoCommit = true
            }
        }
    }

    override fun getProgress(token: String): ProgressRecord? {
        val userId = validateSession(token) ?: return null
        dataSource.connection.use { conn ->
            val sql = """
                SELECT u.id, u.username, p.xp, p.streak, p.completed_levels_json, p.learning_notes
                FROM users u
                JOIN user_progress p ON p.user_id = u.id
                WHERE u.id = ?
            """.trimIndent()
            conn.prepareStatement(sql).use { ps ->
                ps.setLong(1, userId)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return ProgressRecord(
                        userId = rs.getLong("id"),
                        username = rs.getString("username"),
                        xp = rs.getInt("xp"),
                        streak = rs.getInt("streak"),
                        completedLevels = decodeLevels(rs.getString("completed_levels_json")),
                        learningNotes = rs.getString("learning_notes") ?: "",
                    )
                }
            }
        }
    }

    override fun saveProgress(token: String, xp: Int, streak: Int, completedLevels: List<String>): ProgressRecord? {
        return saveProgressWithNotes(token, xp, streak, completedLevels, "")
    }

    private fun saveProgressWithNotes(token: String, xp: Int, streak: Int, completedLevels: List<String>, learningNotes: String): ProgressRecord? {
        val userId = validateSession(token) ?: return null
        val safeXp = xp.coerceAtLeast(0)
        val safeStreak = streak.coerceAtLeast(0)
        val safeLevels = sanitizeCompletedLevels(completedLevels)
        val safeNotes = sanitizeLearningNotes(learningNotes)
        val levelsJson = json.encodeToString(safeLevels)
        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                val username = findUsernameById(conn, userId) ?: return null.also { conn.rollback() }
                ensureProgressRow(conn, userId)
                conn.prepareStatement(
                    """
                    UPDATE user_progress
                    SET xp = ?, streak = ?, completed_levels_json = ?, learning_notes = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE user_id = ?
                    """.trimIndent(),
                ).use { ps ->
                    ps.setInt(1, safeXp)
                    ps.setInt(2, safeStreak)
                    ps.setString(3, levelsJson)
                    ps.setString(4, safeNotes)
                    ps.setLong(5, userId)
                    ps.executeUpdate()
                }
                conn.commit()
                return ProgressRecord(userId, username, safeXp, safeStreak, safeLevels, safeNotes)
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }
    }

    override fun saveProgress(token: String, xp: Int, streak: Int, completedLevels: List<String>, learningNotes: String): ProgressRecord? {
        val userId = validateSession(token) ?: return null
        val safeXp = xp.coerceAtLeast(0)
        val safeStreak = streak.coerceAtLeast(0)
        val safeLevels = sanitizeCompletedLevels(completedLevels)
        val safeNotes = sanitizeLearningNotes(learningNotes)
        val levelsJson = json.encodeToString(safeLevels)
        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                val username = findUsernameById(conn, userId) ?: return null.also { conn.rollback() }
                ensureProgressRow(conn, userId)
                conn.prepareStatement(
                    """
                    UPDATE user_progress
                    SET xp = ?, streak = ?, completed_levels_json = ?, learning_notes = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE user_id = ?
                    """.trimIndent(),
                ).use { ps ->
                    ps.setInt(1, safeXp)
                    ps.setInt(2, safeStreak)
                    ps.setString(3, levelsJson)
                    ps.setString(4, safeNotes)
                    ps.setLong(5, userId)
                    ps.executeUpdate()
                }
                conn.commit()
                return ProgressRecord(userId, username, safeXp, safeStreak, safeLevels, safeNotes)
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }
    }

    override fun getLearningNotes(token: String): String? {
        val userId = validateSession(token) ?: return null
        dataSource.connection.use { conn ->
            conn.prepareStatement("SELECT learning_notes FROM user_progress WHERE user_id = ?").use { ps ->
                ps.setLong(1, userId)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) return null
                    return sanitizeLearningNotes(rs.getString("learning_notes"))
                }
            }
        }
    }

    override fun updateLearningNotes(token: String, notes: String): Boolean {
        val userId = validateSession(token) ?: return false
        val safeNotes = sanitizeLearningNotes(notes)
        dataSource.connection.use { conn ->
            conn.autoCommit = false
            try {
                ensureProgressRow(conn, userId)
                conn.prepareStatement(
                    """
                    UPDATE user_progress
                    SET learning_notes = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE user_id = ?
                    """.trimIndent(),
                ).use { ps ->
                    ps.setString(1, safeNotes)
                    ps.setLong(2, userId)
                    ps.executeUpdate()
                }
                conn.commit()
                return true
            } catch (_: Exception) {
                conn.rollback()
                return false
            } finally {
                conn.autoCommit = true
            }
        }
    }

    private data class UserRow(val id: Long, val username: String, val pinHash: String)

    private fun findUserByUsername(conn: Connection, username: String): UserRow? {
        conn.prepareStatement("SELECT id, username, pin_hash FROM users WHERE username = ?").use { ps ->
            ps.setString(1, username)
            ps.executeQuery().use { rs ->
                if (!rs.next()) return null
                return UserRow(rs.getLong("id"), rs.getString("username"), rs.getString("pin_hash"))
            }
        }
    }

    private fun findUsernameById(conn: Connection, userId: Long): String? {
        conn.prepareStatement("SELECT username FROM users WHERE id = ?").use { ps ->
            ps.setLong(1, userId)
            ps.executeQuery().use { rs ->
                return if (rs.next()) rs.getString("username") else null
            }
        }
    }

    private fun createUser(conn: Connection, username: String, pin: String): UserRow {
        val pinHash = PinHashing.hash(pin)
        conn.prepareStatement(
            "INSERT INTO users (username, pin_hash, created_at) VALUES (?, ?, CURRENT_TIMESTAMP) RETURNING id",
        ).use { ps ->
            ps.setString(1, username)
            ps.setString(2, pinHash)
            ps.executeQuery().use { rs ->
                if (!rs.next()) error("No se pudo crear el usuario")
                val id = rs.getLong(1)
                ensureProgressRow(conn, id)
                return UserRow(id, username, pinHash)
            }
        }
    }

    private fun ensureProgressRow(conn: Connection, userId: Long) {
        conn.prepareStatement(
            """
            INSERT INTO user_progress (user_id, xp, streak, completed_levels_json, updated_at)
            VALUES (?, 0, 0, '[]', CURRENT_TIMESTAMP)
            ON CONFLICT (user_id) DO NOTHING
            """.trimIndent(),
        ).use { ps ->
            ps.setLong(1, userId)
            ps.executeUpdate()
        }
    }

    private fun decodeLevels(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
            .let(::sanitizeCompletedLevels)
    }
}

object DatabaseFactory {
    fun createFromEnv(env: Map<String, String?> = System.getenv()): UserProgressStore {
        val databaseUrl = env["DATABASE_URL"]?.trim()?.takeIf { it.isNotEmpty() }
        if (databaseUrl == null) {
            return InMemoryUserProgressStore()
        }
        val parsed = parseDatabaseUrl(databaseUrl)
        val config = HikariConfig().apply {
            jdbcUrl = parsed.jdbcUrl
            parsed.username?.let { username = it }
            parsed.password?.let { password = it }
            driverClassName = "org.postgresql.Driver"
            maximumPoolSize = 5
            minimumIdle = 1
            isAutoCommit = false
            validate()
        }
        val dataSource = HikariDataSource(config)
        return JdbcUserProgressStore(dataSource).also { it.initialize() }
    }

    internal data class ParsedJdbcConfig(
        val jdbcUrl: String,
        val username: String? = null,
        val password: String? = null,
    )

    internal fun parseDatabaseUrl(raw: String): ParsedJdbcConfig {
        val trimmed = raw.trim()
        if (trimmed.startsWith("jdbc:")) return ParsedJdbcConfig(trimmed)
        val normalized = trimmed
            .replaceFirst("postgres://", "postgresql://")
        val uri = runCatching { java.net.URI(normalized) }.getOrNull()
            ?: return ParsedJdbcConfig(toJdbcUrl(trimmed))
        val userInfo = uri.userInfo
        val (user, pass) = if (!userInfo.isNullOrBlank() && ':' in userInfo) {
            val idx = userInfo.indexOf(':')
            userInfo.substring(0, idx) to userInfo.substring(idx + 1)
        } else {
            userInfo?.takeIf { it.isNotBlank() } to null
        }
        val portPart = if (uri.port > 0) ":${uri.port}" else ""
        val pathPart = uri.rawPath.orEmpty()
        val queryPart = uri.rawQuery?.let { "?$it" }.orEmpty()
        return ParsedJdbcConfig(
            jdbcUrl = "jdbc:postgresql://${uri.host}$portPart$pathPart$queryPart",
            username = user,
            password = pass,
        )
    }

    internal fun toJdbcUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("jdbc:")) return trimmed
        val withoutScheme = trimmed.removePrefix("postgresql://").removePrefix("postgres://")
        return "jdbc:postgresql://$withoutScheme"
    }
}

object PinHashing {
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    fun hash(pin: String): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val digest = pbkdf2(pin, salt, ITERATIONS)
        return listOf(
            "pbkdf2-sha256",
            ITERATIONS.toString(),
            Base64.getEncoder().withoutPadding().encodeToString(salt),
            Base64.getEncoder().withoutPadding().encodeToString(digest),
        ).joinToString("$")
    }

    fun verify(pin: String, encoded: String): Boolean {
        val parts = encoded.split("$")
        if (parts.size != 4 || parts[0] != "pbkdf2-sha256") return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull() ?: return false
        val actual = pbkdf2(pin, salt, iterations)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun pbkdf2(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

object TokenCodec {
    private const val PREFIX = "haru_v1"

    fun issue(userId: Long): String {
        val nonce = ByteArray(18)
        SecureRandom().nextBytes(nonce)
        val nonceEncoded = Base64.getUrlEncoder().withoutPadding().encodeToString(nonce)
        return "$PREFIX.$userId.$nonceEncoded"
    }

    fun userId(token: String?): Long? {
        if (token.isNullOrBlank()) return null
        val parts = token.trim().split(".")
        if (parts.size != 3 || parts[0] != PREFIX) return null
        val userId = parts[1].toLongOrNull() ?: return null
        if (userId <= 0L) return null
        val nonce = runCatching { Base64.getUrlDecoder().decode(parts[2]) }.getOrNull() ?: return null
        if (nonce.isEmpty()) return null
        return userId
    }
}

internal fun normalizeUsername(raw: String?): String = raw?.trim()?.lowercase().orEmpty()

internal fun isValidUsername(username: String): Boolean =
    username.length in 3..32 && username.all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' }

internal fun isValidPin(pin: String?): Boolean = pin != null && pin.length in 4..12 && pin.all { it.isDigit() }

internal fun sanitizeCompletedLevels(levels: List<String>): List<String> =
    levels.asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .filter { level -> level.length <= 16 && level.all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' } }
        .distinct()
        .take(500)
        .toList()

/** Notas pedagogicas compactas, sin saltos de linea ni datos largos. Mantiene ';' como delimitador para mergeLearningNotes. */
internal fun sanitizeLearningNotes(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return raw.trim()
        .replace(Regex("<[^>]*>"), " ")
        .replace(Regex("\\s+"), " ")
        .replace(",", "; ") // Normaliza comas a semicolon-space
        .take(400)
        .trim()
}
