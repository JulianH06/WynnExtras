package julianh06.wynnextras.features.buildplanner.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.lang.reflect.Type;

final class SavedBuildJson {
    private SavedBuildJson() {}

    static Gson create() {
        return new GsonBuilder()
                .registerTypeAdapter(SavedBuild.SavedTome.class,
                        (JsonDeserializer<SavedBuild.SavedTome>) SavedBuildJson::readTome)
                .setPrettyPrinting()
                .create();
    }

    private static SavedBuild.SavedTome readTome(
            JsonElement value,
            Type type,
            JsonDeserializationContext context
    ) throws JsonParseException {
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            return new SavedBuild.SavedTome(value.getAsString());
        }
        if (!value.isJsonObject()) throw new JsonParseException("Invalid saved tome");
        JsonObject object = value.getAsJsonObject();
        JsonElement name = object.get("name");
        if (name == null || !name.isJsonPrimitive() || !name.getAsJsonPrimitive().isString()) {
            throw new JsonParseException("Saved tome has no name");
        }
        JsonElement rawId = object.get("wynnBuilderId");
        Integer id = null;
        if (rawId != null && !rawId.isJsonNull()) {
            if (!rawId.isJsonPrimitive() || !rawId.getAsJsonPrimitive().isNumber()) {
                throw new JsonParseException("Saved tome has an invalid WynnBuilder ID");
            }
            id = rawId.getAsInt();
        }
        return new SavedBuild.SavedTome(id, name.getAsString());
    }
}
