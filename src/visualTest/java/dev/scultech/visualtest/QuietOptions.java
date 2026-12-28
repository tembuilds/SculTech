package dev.scultech.visualtest;

import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Options;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.sounds.SoundSource;

/** No first-start screens, no sound, no pause, same picture on every run. Runs before the first screen is chosen. */
final class QuietOptions {
    private QuietOptions() {}

    static void apply(Minecraft mc) {
        Options options = mc.options;
        options.onboardAccessibility = false;
        options.pauseOnLostFocus = false;
        options.joinedFirstServer = true;
        options.skipMultiplayerWarning = true;
        options.tutorialStep = TutorialSteps.NONE;
    }

    /** Not before the game is fully built: changing some of these reaches into parts that do not exist during mod loading. */
    static void applyLate(Minecraft mc) {
        Options options = mc.options;
        options.narrator().set(NarratorStatus.OFF);
        options.narratorHotkey().set(false);
        options.realmsNotifications().set(false);
        options.telemetryOptInExtra().set(false);
        options.showAutosaveIndicator().set(false);
        for (SoundSource source : SoundSource.values()) {
            options.getSoundSourceOptionInstance(source).set(0.0);
        }
        options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
        options.enableVsync().set(false);
        options.framerateLimit().set(60);
        options.guiScale().set(2);
        options.fov().set(70);
        options.renderDistance().set(6);
        options.chunkSectionFadeInTime().set(0.0);
        options.bobView().set(false);
        options.improvedTransparency().set(false);
        options.save();
    }
}
