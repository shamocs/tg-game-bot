package Bot;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class Database {
    private final String url;
    private final String user;
    private final String password;

    public Database(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public static Database fromEnv() {
        String url = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/Database");
        String user = System.getenv().getOrDefault("DB_USER", "postgres");
        String password = System.getenv().getOrDefault("DB_PASSWORD", "postgres");
        return new Database(url, user, password);
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public void initSchema() {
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
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Не удалось инициализировать схему БД", e);
        }
    }

    public void recordResult(long chatId, String gameId, GameOutcome outcome) {
        String safeGameId = (gameId == null || gameId.isBlank()) ? "unknown" : gameId;
        int winInc = outcome == GameOutcome.WIN ? 1 : 0;
        int lossInc = outcome == GameOutcome.LOSS ? 1 : 0;
        int drawInc = outcome == GameOutcome.DRAW ? 1 : 0;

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
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, chatId);
            stmt.setString(2, safeGameId);
            stmt.setInt(3, winInc);
            stmt.setInt(4, lossInc);
            stmt.setInt(5, drawInc);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Ошибка записи результата в БД: " + e.getMessage());
        }
    }

    public String getStatsText(long chatId) {
        String sql = """
                SELECT game_id, games_played, wins, losses, draws
                FROM player_game_stats
                WHERE chat_id = ?
                ORDER BY game_id
                """;

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, chatId);
            try (ResultSet rs = stmt.executeQuery()) {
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

                    sb.append("• ").append(gameId).append(": ")
                            .append(played).append(" игр (W: ").append(wins)
                            .append(" / L: ").append(losses)
                            .append(" / D: ").append(draws).append(")\n");
                }

                if (totalGames == 0) {
                    return "Статистики пока нет. Сыграй первую партию через /play!";
                }

                sb.append("\nВсего: ").append(totalGames)
                        .append(" игр | Побед: ").append(totalWins)
                        .append(" | Поражений: ").append(totalLosses)
                        .append(" | Ничьих: ").append(totalDraws);

                return sb.toString();
            }
        } catch (SQLException e) {
            System.err.println("Ошибка чтения статистики из БД: " + e.getMessage());
            return "Не удалось загрузить статистику.";
        }
    }

    public enum GameOutcome {
        WIN, LOSS, DRAW
    }
}