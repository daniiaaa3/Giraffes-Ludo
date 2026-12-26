package Controller;

import Model.AnimationSpeed;
import Model.TurnTimerOption;
import Model.GameSettings;
import Model.GameTheme;
import Model.SettingsService;
import Model.SoundEffect;
import Model.SoundManager;
import View.SettingsView;

/**
 * Connects the Settings screen to the {@link SettingsService}: every control
 * changes the real, saved preference, and the screen always shows the
 * current preferences (also after Reset to Defaults).
 *
 * MVC Component: Controller. Assignment 7 - Bonus 3 (Game Settings).
 */
public class SettingsController {

    private final SettingsView view;
    private final SettingsService service;
    private final SoundManager sound;
    private boolean updatingView;

    public SettingsController(SettingsView view, SettingsService service,
            SoundManager sound, Runnable onBack) {
        if (view == null || service == null || sound == null
                || onBack == null) {
            throw new IllegalArgumentException(
                    "Settings dependencies cannot be null.");
        }
        this.view = view;
        this.service = service;
        this.sound = sound;

        view.getSoundCheckBox().setOnAction(event -> {
            if (!updatingView) {
                service.setSoundEnabled(view.getSoundCheckBox().isSelected());
                reportSaved();
            }
        });
        view.getVolumeSlider().valueProperty().addListener(
                (observable, previous, current) -> {
                    if (!updatingView) {
                        service.setVolume((int) Math.round(current.doubleValue()),
                                !view.getVolumeSlider().isValueChanging());
                        reportSaved();
                    }
                });
        view.getVolumeSlider().valueChangingProperty().addListener(
                (observable, was, isChanging) -> {
                    if (!isChanging && !updatingView) {
                        service.persist();
                        reportSaved();
                    }
                });
        view.getNormalSpeedButton().setOnAction(
                event -> chooseSpeed(AnimationSpeed.NORMAL));
        view.getFastSpeedButton().setOnAction(
                event -> chooseSpeed(AnimationSpeed.FAST));
        for (TurnTimerOption option : TurnTimerOption.values()) {
            view.getTurnTimerButton(option).setOnAction(
                    event -> chooseTimer(option));
        }
        for (GameTheme theme : GameTheme.values()) {

            view.getThemeButton(theme).setOnAction(event -> {

                if (!updatingView) {
                    service.setTheme(theme);
                    reportSaved();
                }
            });
        }

        for (var control : view.getAccessibilityControls()) {
            control.setOnAction(event -> {
                if (!updatingView) {
                    service.setAccessibility(
                            view.getSelectedAccessibility());
                    reportSaved();
                }
            });
        }

        view.getResetButton().setOnAction(event -> {
            service.resetToDefaults();
            reportSaved();
            if (service.getLastSaveError() == null) {
                view.setStatus("Settings reset to defaults.", false);
            }
        });
        view.getTestSoundButton().setOnAction(event -> {
            if (service.getSettings().isAudible()) {
                sound.play(SoundEffect.DICE_ROLL);
            } else {
                view.setStatus(service.getSettings().soundEnabled()
                        ? "The volume is at 0%." : "Sound effects are off.",
                        true);
            }
        });
        view.getBackButton().setOnAction(event -> onBack.run());

        service.addListener(this::show);
    }

    private void chooseTimer(TurnTimerOption option) {
        if (!updatingView) {
            service.setTurnTimer(option);
            reportSaved();
        }
    }

    private void chooseSpeed(AnimationSpeed speed) {
        if (!updatingView) {
            service.setAnimationSpeed(speed);
            reportSaved();
        }
    }

    private void show(GameSettings settings) {
        updatingView = true;
        try {
            view.showSettings(settings);
        } finally {
            updatingView = false;
        }
    }

    private void reportSaved() {
        if (service.getLastSaveError() != null) {
            view.setStatus("Could not save settings: "
                    + service.getLastSaveError().getMessage(), true);
        } else {
            view.setStatus("Saved", false);
        }
    }
}
