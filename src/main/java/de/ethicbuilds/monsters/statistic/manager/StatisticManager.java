package de.ethicbuilds.monsters.statistic.manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.inject.Inject;
import de.ethicbuilds.monsters.Main;
import de.ethicbuilds.monsters.gameplay.manager.GameManager;
import de.ethicbuilds.monsters.gameplay.manager.WaveManager;
import de.ethicbuilds.monsters.player.GamePlayer;
import de.ethicbuilds.monsters.player.manager.UserManager;
import de.ethicbuilds.monsters.statistic.dto.RoundStatsDto;

import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class StatisticManager {
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @Inject
    private GameManager gameManager;
    @Inject
    private WaveManager waveManager;
    @Inject
    private UserManager userManager;

    private Map<UUID, RoundStatsDto> roundStats = new HashMap<>();
    private Gson gson;

    public StatisticManager() {
        gson = new GsonBuilder().setPrettyPrinting().create();
    }

    public void saveStats(GamePlayer gamePlayer) {
        roundStats.put(
                gamePlayer.getPlayer().getUniqueId(),
                new RoundStatsDto(
                        gamePlayer.getPlayer().getUniqueId(),
                        gameManager.getGameConfig().getMapName(),
                        waveManager.getCurrentWave(),
                        gamePlayer.getKilledZombies(),
                        gamePlayer.getHeadshots(),
                        gamePlayer.getRevives()
                )
        );

        if (roundStats.size() == userManager.getGamePlayers().size()) sendRoundStats();
    }

    // Round end runs on the main thread: never wait for the GameManager here
    private void sendRoundStats() {
        var request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8080/gameManager/api/statistic/save"))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .header(Main.SECRET_HEADER, Main.getINSTANCE().gameManagerSecret())
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(roundStats.values())))
                .build();

        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, error) -> {
            if (error != null) {
                System.err.println("Round stats not saved: " + error.getMessage());
            } else if (response.statusCode() != HttpURLConnection.HTTP_OK) {
                System.err.println("Round stats not saved: " + response.statusCode() + " " + response.body());
            }
        });
    }
}
