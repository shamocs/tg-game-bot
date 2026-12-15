package commands;

import bot.BotAttachment;
import bot.BotReply;
import bot.Database;
import stats.StatLine;
import stats.StatsChartRenderer;

import java.util.List;
import java.util.Map;

public class StatsCommand implements BotReplyCommand {
    private final Database database;
    private final StatsChartRenderer chartRenderer = new StatsChartRenderer();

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
        return reply(chatId, arg).text();
    }

    @Override
    public BotReply reply(long chatId, String arg) {
        String text = database.getStatsText(chatId);
        Map<String, StatLine> stats = database.getStats(chatId);
        if (stats.isEmpty()) {
            return BotReply.text(text);
        }

        byte[] chart = chartRenderer.render(stats);
        return BotReply.of(text, List.of(BotAttachment.imageBytes(chart, null)));
    }
}
