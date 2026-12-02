package commands;

import bot.Database;

public class TopCommand implements Command {
    public static final int DEFAULT_LIMIT = 10;

    private final Database database;

    public TopCommand(Database database) {
        this.database = database;
    }

    @Override
    public String execute(long chatId, String arg) {
        return database.getTopText(chatId, DEFAULT_LIMIT);
    }

    @Override
    public String getName() {
        return "/top";
    }

    @Override
    public String getHelp() {
        return "🏆 *Справка по команде /top:*\nПоказывает таблицу лидеров — топ-" + DEFAULT_LIMIT
                + " игроков по количеству побед.";
    }
}
