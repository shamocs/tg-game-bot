package commands;

import bot.Database;

public class StatsCommand implements Command {
    private final Database database;

    public StatsCommand(Database database) {
        this.database = database;
    }

    @Override
    public String getName() {
        return "/stats";
    }

    @Override
    public String getHelp() {
        return "Показать статистику игр";
    }

    @Override
    public String execute(long chatId, String arg) {
        return database.getStatsText(chatId);
    }
}