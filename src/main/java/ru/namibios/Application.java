package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
public class Application {

    public static void main(String[] args) {

        log.info("Start program..");

        Config config = Config.load(Config.CONFIG_FILE);
        Config.setInstance(config);
        config.print();

        MainFrame mainFrame = createWindow(config);
        SchedulerManager schedulerManager = new SchedulerManager(mainFrame);

        mainFrame.setSaveAction(() -> save(mainFrame, schedulerManager));
        mainFrame.setSyncAction(() -> synchronize(mainFrame, schedulerManager));

        Runtime.getRuntime().addShutdownHook(new Thread(schedulerManager::stop, "scheduler-shutdown"));

        prepareStartup(config, mainFrame);

        log.info("End program..");
    }

    /**
     * Builds the window on the event dispatch thread and waits for it: Swing components belong to that
     * thread, and the constructor both fills the fields from the settings and makes the window visible.
     * Everything else in {@code main} stays on the main thread, which the window never touches.
     */
    private static MainFrame createWindow(Config config) {
        AtomicReference<MainFrame> window = new AtomicReference<>();

        try {
            SwingUtilities.invokeAndWait(() -> window.set(new MainFrame(config)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while opening the client window", e);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Cannot open the client window", e.getCause());
        }

        return window.get();
    }

    /**
     * Reports configuration and connectivity problems at startup, but deliberately sends nothing:
     * the first synchronization is the one triggered by «Синхронизация», and the schedule is armed
     * only from that point on.
     */
    private static void prepareStartup(Config config, MainFrame mainFrame) {
        // The window has no «Сохранить» button any more, so say how a setting is applied.
        mainFrame.appendLog(MessageError.SETTINGS_APPLIED_ON_EDIT);

        List<String> errors = config.validate(mainFrame.folderScan());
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
        AccountScanner.FolderScan scan = mainFrame.folderScan();

        List<String> errors = config.validate(scan);
        if (errors.isEmpty()) {
            // The settings are valid again, so a stale settings error must go - while a synchronization
            // failure reported in the same place has to survive an edit that changed nothing.
            mainFrame.clearConfigError();
        } else {
            mainFrame.showConfigErrors(errors);
        }

        // A wrong game folder or an account that is not picked yet must not stop the file from being
        // written: they are not part of what makes the settings usable, and blocking the write would
        // cost the user the key they have just pasted while the folder was unavailable.
        if (!config.errorsBlockingSave(scan).isEmpty()) {
            return;
        }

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

        // The folder may have become available since the client last looked at it, and a press of the
        // button is the moment to look again: the settings are checked against the scan the window took
        // while filling the account list, which is deliberately not refreshed on every committed edit.
        mainFrame.rescanFolder();

        // What is on screen, not the stored instance: MainFrame commits the edit before calling us,
        // so an edit that was rejected as incomplete must stop the synchronization here instead of
        // silently starting it with the settings the user has just replaced.
        Config config = mainFrame.readConfig();

        List<String> errors = config.validate(mainFrame.folderScan());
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
