package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.List;

@Slf4j
public class Application {

    public static void main(String[] args) {

        log.info("Start program..");

        Config config = Config.load(Config.CONFIG_FILE);
        Config.setInstance(config);
        config.print();

        MainFrame mainFrame = new MainFrame(config);
        SchedulerManager schedulerManager = new SchedulerManager(mainFrame);

        mainFrame.setSaveAction(() -> save(mainFrame, schedulerManager));
        mainFrame.setSyncAction(() -> synchronize(mainFrame, schedulerManager));

        Runtime.getRuntime().addShutdownHook(new Thread(schedulerManager::stop, "scheduler-shutdown"));

        prepareStartup(config, mainFrame);

        log.info("End program..");
    }

    /**
     * Reports configuration and connectivity problems at startup, but deliberately sends nothing:
     * the first synchronization is the one triggered by «Синхронизация», and the schedule is armed
     * only from that point on.
     */
    private static void prepareStartup(Config config, MainFrame mainFrame) {
        // The window has no «Сохранить» button any more, so say how a setting is applied.
        mainFrame.appendLog(MessageError.SETTINGS_APPLIED_ON_EDIT);

        List<String> errors = config.validate();
        if (!errors.isEmpty()) {
            mainFrame.showConfigErrors(errors);
            mainFrame.appendLog(MessageError.CONFIG_INCOMPLETE);
            return;
        }

        if (hasNoConnection()) {
            mainFrame.appendLog(MessageError.CONNECTION_FAILED);
            return;
        }

        mainFrame.appendLog(MessageError.FIRST_SYNC_MANUAL);
    }

    private static boolean hasNoConnection() {
        return new FilterChain(List.of(new ConnectionValidator())).isBlock();
    }

    private static void save(MainFrame mainFrame, SchedulerManager schedulerManager) {
        Config config = mainFrame.readConfig();

        List<String> errors = config.validate();
        if (!errors.isEmpty()) {
            mainFrame.showConfigErrors(errors);
            return;
        }

        // The settings are valid again, so a stale settings error must go - while a synchronization
        // failure reported in the same place has to survive an edit that changed nothing.
        mainFrame.clearConfigError();

        // This runs on every committed edit, so an unchanged window must not rewrite the file, add a
        // log line and restart the schedule.
        if (config.equals(Config.getInstance())) {
            return;
        }

        try {
            config.save(Config.CONFIG_FILE);
        } catch (IOException e) {
            log.error("Cannot save settings to {}", Config.CONFIG_FILE.toAbsolutePath(), e);
            mainFrame.showConfigErrors(List.of(MessageError.CONFIG_SAVE_FAILED));
            return;
        }

        Config.setInstance(config);
        mainFrame.appendLog(MessageError.CONFIG_SAVED);

        // A new interval applies to a schedule that is already running; saving never starts it.
        if (schedulerManager.isRunning()) {
            schedulerManager.start(config);
        }
    }

    private static void synchronize(MainFrame mainFrame, SchedulerManager schedulerManager) {
        // The button is a one-time kick-off: arming the schedule disables it for the rest of the
        // session, so a manual synchronization can never queue a second round of tasks.
        if (schedulerManager.isRunning()) {
            log.info("The schedule already runs, ignoring the manual synchronization");
            return;
        }

        // What is on screen, not the stored instance: MainFrame commits the edit before calling us,
        // so an edit that was rejected as incomplete must stop the synchronization here instead of
        // silently starting it with the settings the user has just replaced.
        Config config = mainFrame.readConfig();

        List<String> errors = config.validate();
        if (!errors.isEmpty()) {
            mainFrame.showConfigErrors(errors);
            return;
        }

        mainFrame.showConfigErrors(List.of());
        mainFrame.appendLog(MessageError.SYNC_STARTED);

        // Disabled before the schedule starts, on the event dispatch thread, so a second click that
        // is already queued finds the button inactive.
        mainFrame.setSyncEnabled(false);
        schedulerManager.start(config);
        mainFrame.appendLog(MessageError.SCHEDULE_STARTED);

        schedulerManager.syncNow();
    }
}
