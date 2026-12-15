package bot;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

import stats.StatLine;

public class Database {
    private final String url;
    private final String user;
    private final String password;

    public Database(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public static Database getData() {
        String url = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/Database");
        String user = System.getenv().getOrDefault("DB_USER", "postgres");
        String password = System.getenv().getOrDefault("DB_PASSWORD", "postgres");
        return new Database(url, user, password);
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public void initTable() {
        String sql = """
                CREATE TABLE IF NOT EXISTS player_game_stats (
                    chat_id BIGINT NOT NULL,
                    game_id VARCHAR(64) NOT NULL,
                    games_played INT NOT NULL DEFAULT 0,
                    wins INT NOT NULL DEFAULT 0,
                    losses INT NOT NULL DEFAULT 0,
                    draws INT NOT NULL DEFAULT 0,
                    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
                    PRIMARY KEY (chat_id, game_id)
                )
                """;

        try (Connection conn = getConnection();
             Statement st = conn.createStatement()) {
            st.execute(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Не удалось инициализировать таблицу БД", e);
        }
    }

    public void recordResult(long chatId, String gameId, GameResult outcome) {
        String safeGameId = (gameId == null || gameId.isBlank()) ? "unknown" : gameId;
        int win = 0;
        int loss = 0;
        int draw = 0;

        if (outcome != null) {
            switch (outcome) {
                case WIN -> win = 1;
                case LOSS -> loss = 1;
                case DRAW -> draw = 1;
            }
        }

        String sql = """
                INSERT INTO player_game_stats (chat_id, game_id, games_played, wins, losses, draws, updated_at)
                VALUES (?, ?, 1, ?, ?, ?, NOW())
                ON CONFLICT (chat_id, game_id) DO UPDATE SET
                    games_played = player_game_stats.games_played + 1,
                    wins = player_game_stats.wins + EXCLUDED.wins,
                    losses = player_game_stats.losses + EXCLUDED.losses,
                    draws = player_game_stats.draws + EXCLUDED.draws,
                    updated_at = NOW()
                """;

        try (Connection conn = getConnection();
             PreparedStatement st = conn.prepareStatement(sql)) {

            st.setLong(1, chatId);
            st.setString(2, safeGameId);
            st.setInt(3, win);
            st.setInt(4, loss);
            st.setInt(5, draw);
            st.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Ошибка записи результата в БД: " + e.getMessage());
        }
    }

    /** Сырые цифры статистики для графика: игра -> победы/поражения/ничьи. */
    public Map<String, StatLine> getStats(long chatId) {
        String sql = """
                SELECT game_id, wins, losses, draws
                FROM player_game_stats
                WHERE chat_id = ?
                ORDER BY game_id
                """;

        Map<String, StatLine> result = new LinkedHashMap<>();
        try (Connection conn = getConnection();
             PreparedStatement st = conn.prepareStatement(sql)) {

            st.setLong(1, chatId);
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    result.put(rs.getString("game_id"),
                            new StatLine(rs.getInt("wins"), rs.getInt("losses"), rs.getInt("draws")));
                }
            }
        } catch (SQLException e) {
            System.out.println("Ошибка чтения статистики из БД: " + e.getMessage());
        }
        return result;
    }

    public String getStatsText(long chatId) {
        String sql = """
                SELECT game_id, games_played, wins, losses, draws
                FROM player_game_stats
                WHERE chat_id = ?
                ORDER BY game_id
                """;

        try (Connection conn = getConnection();
             PreparedStatement st = conn.prepareStatement(sql)) {

            st.setLong(1, chatId);
            try (ResultSet rs = st.executeQuery()) {
                StringBuilder sb = new StringBuilder("Твоя статистика:\n\n");
                int totalGames = 0;
                int totalWins = 0;
                int totalLosses = 0;
                int totalDraws = 0;

                while (rs.next()) {
                    String gameId = rs.getString("game_id");
                    int played = rs.getInt("games_played");
                    int wins = rs.getInt("wins");
                    int losses = rs.getInt("losses");
                    int draws = rs.getInt("draws");

                    totalGames += played;
                    totalWins += wins;
                    totalLosses += losses;
                    totalDraws += draws;

                    sb.append("* " + gameId + ": "
                            + played + " игр (W: " + wins
                            + " / L: " + losses
                            + " / D: " + draws + ")\n");
                }

                if (totalGames == 0) {
                    return "Статистики пока нет. Сыграй первую партию через /play!";
                }

                sb.append("Всего: \n" + totalGames
                        + " игр | Побед: " + totalWins
                        + " | Поражений: " + totalLosses
                        + " | Ничьих: " + totalDraws);

                return sb.toString();
            }
        } catch (SQLException e) {
            System.out.println("Ошибка чтения статистики из БД: " + e.getMessage());
            return "Не удалось загрузить статистику.";
        }
    }

    public String getTopText(long requesterChatId, int limit) {
        String sql = """
                SELECT chat_id,
                       SUM(wins) AS wins,
                       SUM(games_played) AS games_played
                FROM player_game_stats
                GROUP BY chat_id
                HAVING SUM(wins) > 0
                ORDER BY SUM(wins) DESC, SUM(games_played) ASC, chat_id ASC
                LIMIT ?
                """;

        try (Connection conn = getConnection();
             PreparedStatement st = conn.prepareStatement(sql)) {

            st.setInt(1, limit);
            try (ResultSet rs = st.executeQuery()) {
                StringBuilder sb = new StringBuilder("🏆 Таблица лидеров (топ-" + limit + "):\n\n");
                int rank = 0;

                while (rs.next()) {
                    rank++;
                    long playerId = rs.getLong("chat_id");
                    int wins = rs.getInt("wins");
                    int games = rs.getInt("games_played");

                    sb.append(rank).append(". Игрок #").append(rank)
                            .append(" — ").append(wins).append(" ")
                            .append(plural(wins, "победа", "победы", "побед"))
                            .append(" (").append(games).append(" ")
                            .append(plural(games, "игра", "игры", "игр")).append(")");

                    if (playerId == requesterChatId) {
                        sb.append(" (ты)");
                    }
                    sb.append("\n");
                }

                if (rank == 0) {
                    return "🏆 Таблица лидеров:\n\nПока нет результатов. Сыграй первую партию через /play!";
                }

                return sb.toString();
            }
        } catch (SQLException e) {
            System.out.println("Ошибка чтения таблицы лидеров из БД: " + e.getMessage());
            return "Не удалось загрузить таблицу лидеров.";
        }
    }

    private static String plural(int n, String one, String few, String many) {
        int mod10 = Math.abs(n) % 10;
        int mod100 = Math.abs(n) % 100;
        if (mod10 == 1 && mod100 != 11) {
            return one;
        }
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
            return few;
        }
        return many;
    }

    public enum GameResult {
        WIN, LOSS, DRAW
    }
}