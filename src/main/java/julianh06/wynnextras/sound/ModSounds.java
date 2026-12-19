package julianh06.wynnextras.sound;

import julianh06.wynnextras.core.WynnExtras;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.Identifier;

import julianh06.wynnextras.features.misc.SourceOfThruth;

public class ModSounds {
    //Dont forget to edit the sounds.json if you want to add a new sound here

    public static final SoundEvent YES = registerSoundEvent("yes");
    public static final SoundEvent NO = registerSoundEvent("no");
    public static final SoundEvent NOTHING = registerSoundEvent("nothing");
    public static final SoundEvent IDTS = registerSoundEvent("idts");
    public static final SoundEvent ASKAGAIN = registerSoundEvent("askagain");
    public static final SoundEvent NEITHER = registerSoundEvent("neither");
    public static final SoundEvent SKELETON = registerSoundEvent("skeleton");
    public static final SoundEvent AMOGUS = registerSoundEvent("amogus");

    private static SoundEvent registerSoundEvent(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(WynnExtras.MOD_ID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void registerSounds() {
        SourceOfThruth.addSound(YES);
        SourceOfThruth.addSound(NO);
        SourceOfThruth.addSound(NOTHING);
        SourceOfThruth.addSound(IDTS);
        SourceOfThruth.addSound(ASKAGAIN);
        SourceOfThruth.addSound(NEITHER);
    }
}
