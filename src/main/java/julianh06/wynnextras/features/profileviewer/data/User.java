package julianh06.wynnextras.features.profileviewer.data;

import julianh06.wynnextras.utils.WynncraftApiHandler;

import java.util.ArrayList;
import java.util.List;

public class User {
    private String uuid;
    private String playerName;
    private Long updatedAt;
    private String modVersion;
    private List<Aspect> aspects = new ArrayList<>();

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public Long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getModVersion() {
        return modVersion;
    }

    public void setModVersion(String modVersion) {
        this.modVersion = modVersion;
    }

    public List<Aspect> getAspects() {
        return WynncraftApiHandler.filterAspectsToOfficial(aspects);
    }

    public void setAspects(List<Aspect> aspects) {
        this.aspects = aspects;
    }
}
