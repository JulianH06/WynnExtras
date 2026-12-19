package julianh06.wynnextras.features.leaderboardviewer;

import com.mojang.authlib.GameProfile;
import julianh06.wynnextras.features.profileviewer.PVScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class LeaderboardPlayerSkinService {
    private static final Map<UUID, CompletableFuture<Identifier>> CACHE = new ConcurrentHashMap<>();

    private LeaderboardPlayerSkinService() {
    }

    public static CompletableFuture<Identifier> fetchSkin(String uuid, String name) {
        UUID profileId;
        try {
            profileId = UUID.fromString(uuid);
        } catch (Exception ignored) {
            return CompletableFuture.completedFuture(DefaultPlayerSkin.getDefaultSkin().body().texturePath());
        }

        return CACHE.computeIfAbsent(profileId, id -> CompletableFuture
                .supplyAsync(() -> {
                    try {
                        PVScreen.SkinData skin = PVScreen.fetchSkin(id);
                        return PVScreen.createProfileWithSkin(id, name == null ? id.toString() : name, skin);
                    } catch (Exception exception) {
                        throw new RuntimeException(exception);
                    }
                })
                .thenCompose(LeaderboardPlayerSkinService::loadTexture)
                .exceptionally(error -> DefaultPlayerSkin.getDefaultSkin().body().texturePath()));
    }

    private static CompletableFuture<Identifier> loadTexture(GameProfile profile) {
        return Minecraft.getInstance().getSkinManager().get(profile)
                .thenApply(skin -> skin
                        .map(textures -> textures.body().texturePath())
                        .orElseGet(() -> DefaultPlayerSkin.getDefaultSkin().body().texturePath()));
    }
}
