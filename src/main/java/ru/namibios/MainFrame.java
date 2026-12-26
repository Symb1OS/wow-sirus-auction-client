package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The client window: editable settings, a manual synchronization button and a status log.
 *
 * Every public method is safe to call from any thread - the components are only ever touched on
 * the event dispatch thread.
 */
@Slf4j
public class MainFrame implements SyncStatusListener {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter SCAN_TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM HH:mm");
    private static final Duration STALE_SCAN_THRESHOLD = Duration.ofHours(12);

    /** How many recent messages the log keeps; older ones are dropped whole, never cut in half. */
    private static final int LOG_MESSAGE_LIMIT = 500;

    /** Tall enough for a settings problem and a failed synchronization at the same time. */
    private static final int ERROR_ROWS = 6;

    /** How long a field must stay unchanged before its value is committed. */
    private static final int SAVE_DELAY_MS = 1000;

    /** HTTP 409: the backend already has this exact Auctionator.lua upload. */
    static final int CONFLICT = 409;

    /** HTTP 429: the backend asked to slow down; a temporary hint, not a broken configuration. */
    static final int TOO_MANY_REQUESTS = 429;

    private final JFrame frame = new JFrame("WoW Sirus Auction Client");

    private final JTextField keyField = new JTextField();
    private final JTextField gamePathField = new JTextField();
    private final JComboBox<String> accountBox = new JComboBox<>();
    private final JTextField priceScheduleField = new JTextField();
    private final JTextField historyScheduleField = new JTextField();

    private final JTextPane logArea = new JTextPane();

    /** What the log holds. The view renders it on every message; how much is kept is decided here. */
    private final MessageLog messageLog = new MessageLog(LOG_MESSAGE_LIMIT);

    private final JTextArea errorArea = new JTextArea(ERROR_ROWS, 1);

    private final JButton syncButton = new JButton("Синхронизация");
    private final JButton browseButton = new JButton("Обзор..");

    private final Config config;

    private Runnable saveAction = () -> { };
    private Runnable syncAction = () -> { };

    /** The settings problem on screen, empty when the settings are complete. */
    private String configError = "";

    /** The last failed synchronization, empty after a successful one. */
    private String syncError = "";

    /**
     * Commits the settings once the fields have stopped changing for {@link #SAVE_DELAY_MS}.
     * Restarted on every edit, so a value is saved after it has settled - neither on every keystroke,
     * nor only when the field is left.
     */
    private final Timer saveTimer = new Timer(SAVE_DELAY_MS, e -> commitEdits());

    /** The folder the account list was last built for, so a commit does not rescan it needlessly. */
    private String accountsPath = "";

    /**
     * What that folder was found to hold: the accounts with a scan and whether it is a game folder at
     * all. Published for the settings check, which runs on every committed edit and must not read the
     * folder a second time. Written on the event dispatch thread, read from anywhere - hence volatile.
     */
    private volatile AccountScanner.FolderScan folderScan = AccountScanner.FolderScan.EMPTY;

    /** True while the fields are being filled in code, so that it does not count as a user edit. */
    private boolean loading;

    public MainFrame(Config config) {
        this.config = config;

        ThemeManager.current().install();
        setWindowIcon();
        fillFields(config);
        buildLayout();

        saveTimer.setRepeats(false);
        syncButton.addActionListener(e -> synchronizeFromWindow());
        browseButton.addActionListener(e -> chooseGameFolder());
        accountBox.addActionListener(e -> commitEdits());

        // There is no «Сохранить» button: a field is committed once its value has stayed unchanged
        // for a second, so a half-typed key or folder is never saved just because the user clicked
        // another window. Every field is watched, including the folder: a path typed by hand must
        // take effect as well, and the account list follows it from the commit itself.
        DocumentListener editWatcher = new EditWatcher();
        for (JTextField field : List.of(keyField, gamePathField, priceScheduleField, historyScheduleField)) {
            field.getDocument().addDocumentListener(editWatcher);
        }

        // An edit made less than a second before the window was closed has not been committed yet.
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                flushPendingSave();
            }
        });

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        // Sized for the widest settings label, the full six-row error area and a readable log at once.
        frame.setSize(760, 620);
        frame.setMinimumSize(new Dimension(700, 520));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    /** Uses the launcher's "N" logo; a missing resource must not stop the window from opening. */
    private void setWindowIcon() {
        try (InputStream icon = MainFrame.class.getResourceAsStream("app-icon.png")) {
            if (icon == null) {
                log.warn("Client icon resource is missing");
                return;
            }
            frame.setIconImage(new ImageIcon(icon.readAllBytes()).getImage());
        } catch (IOException e) {
            log.warn("Cannot load client icon", e);
        }
    }

    /**
     * Sets what commits an edited setting. It is invoked on every committed edit instead of on a
     * button press, so the action itself decides whether there is anything to save.
     */
    public void setSaveAction(Runnable action) {
        this.saveAction = action;
    }

    public void setSyncAction(Runnable action) {
        this.syncAction = action;
    }

    /** Enables or disables the manual synchronization button. */
    public void setSyncEnabled(boolean enabled) {
        onEventDispatchThread(() -> syncButton.setEnabled(enabled));
    }

    public Config readConfig() {
        return config.withUserSettings(
                keyField.getText(),
                gamePathField.getText(),
                selectedAccount(),
                priceScheduleField.getText(),
                historyScheduleField.getText());
    }

    /**
     * What the folder in the path field was found to hold - the accounts with a scan and whether it is
     * a game folder at all. It is the same look at the disk that fills the account list, so checking the
     * settings needs no folder access of its own. Safe to call from any thread.
     */
    public AccountScanner.FolderScan folderScan() {
        return folderScan;
    }

    /**
     * Looks at the folder again and rebuilds the account list with it. The settings check reuses the scan
     * taken here, so a folder that has come back in the meantime - a drive that was unavailable while the
     * fields were filled in - would otherwise stay judged as it was. The manual synchronization calls this
     * first: a button press is a rare, deliberate moment where one more look at the disk costs nothing,
     * unlike the commits that run while the user types.
     */
    public void rescanFolder() {
        onEventDispatchThread(() -> refreshAccounts(selectedAccount()));
    }

    public void showConfigErrors(List<String> errors) {
        String message = String.join(System.lineSeparator(), errors);

        onEventDispatchThread(() -> {
            configError = message;
            renderErrors();
        });
    }

    /** Clears a settings error, leaving a synchronization failure on screen untouched. */
    public void clearConfigError() {
        onEventDispatchThread(() -> {
            configError = "";
            renderErrors();
        });
    }

    public void appendLog(String message) {
        appendLog(message, LogLevel.SYSTEM);
    }

    /** Appends a message with the level that decides its colour in the log. */
    private void appendLog(String message, LogLevel level) {
        onEventDispatchThread(() -> appendLine(message, level));
    }

    @Override
    public void onSync(SyncOutcome outcome) {
        appendLog(describe(outcome), logLevel(outcome));

        if (outcome.success()) {
            clearSyncError();
        } else {
            showSyncError(outcome.message());
        }
    }

    /**
     * Repeats a failed synchronization in the red error area, not only in the scrolling status log.
     * A wrong key or a tariff without synchronization is otherwise visible only in the console.
     */
    private void showSyncError(String message) {
        String reason = failureReason(message);

        onEventDispatchThread(() -> {
            syncError = reason;
            renderErrors();
        });
    }

    /** The next successful synchronization is the only thing that clears a synchronization failure. */
    private void clearSyncError() {
        onEventDispatchThread(() -> {
            syncError = "";
            renderErrors();
        });
    }

    /**
     * Shows a settings problem and a synchronization failure together, each on its own lines. They are
     * independent - one says what to fix, the other what the server answered - so the area renders both
     * instead of letting whichever came last hide the other, and clearing one leaves the other in place.
     */
    private void renderErrors() {
        errorArea.setText(Stream.of(configError, syncError)
                .filter(text -> !text.isBlank())
                .collect(Collectors.joining(System.lineSeparator() + System.lineSeparator())));
    }

    /**
     * Starts the synchronization and commits what is still in the fields first: the click may well
     * arrive before the save delay of the last edit has expired.
     */
    private void synchronizeFromWindow() {
        flushPendingSave();
        syncAction.run();
    }

    /** Restarts the save delay, so a value is committed only once the typing has stopped. */
    private void scheduleSave() {
        if (loading) {
            return;
        }
        saveTimer.restart();
    }

    /**
     * Commits the settings the user has edited. There is no «Сохранить» button, so the save delay
     * expiring, picking a folder or an account, starting a synchronization and closing the window all
     * end up here; whether anything is actually written is decided by the action itself.
     */
    private void commitEdits() {
        if (loading) {
            return;
        }
        refreshAccountsIfPathChanged();
        saveAction.run();
    }

    /** Commits a pending edit now instead of waiting for the save delay to expire. */
    private void flushPendingSave() {
        saveTimer.stop();
        commitEdits();
    }

    /** A folder typed by hand may point at another set of accounts, so the list follows it. */
    private void refreshAccountsIfPathChanged() {
        String path = gamePathField.getText();
        if (path.equals(accountsPath)) {
            return;
        }
        refreshAccounts(selectedAccount());
    }

    private void appendLine(String message, LogLevel level) {
        messageLog.add(message, level);
        // The whole log is rendered instead of being appended to and trimmed: the trim used to count the
        // rows a wrapped message occupies, so it dropped far more messages than intended on a narrow
        // window and could leave a fragment of one behind. Rebuilding 500 messages costs nothing at the
        // rate messages arrive here (one per synchronization attempt).
        StyledDocument document = logArea.getStyledDocument();
        try {
            document.remove(0, document.getLength());
            for (MessageLog.Entry entry : messageLog.entries()) {
                document.insertString(document.getLength(), entry.text() + System.lineSeparator(),
                        attributes(entry.level()));
            }
        } catch (javax.swing.text.BadLocationException e) {
            // The document was just cleared and the offsets come straight from it; this cannot happen
            // unless the view is changed underneath us. Never let a log write break the caller.
            log.error("Cannot render the status log", e);
        }
        logArea.setCaretPosition(document.getLength());
    }

    /** Package-private so the colour mapping can be tested without starting Swing. */
    static SimpleAttributeSet attributes(LogLevel level) {
        SimpleAttributeSet attributes = new SimpleAttributeSet();
        Color color = level == null ? null : level.color();
        // Do not write a null attribute: StyleConstants.getForeground() would report black for it,
        // whereas an absent attribute lets the text pane keep its own default text colour.
        if (color != null) {
            StyleConstants.setForeground(attributes, color);
        }
        return attributes;
    }

    private String describe(SyncOutcome outcome) {
        String time = TIME_FORMAT.format(LocalDateTime.ofInstant(outcome.at(), ZoneId.systemDefault()));
        return time + "  " + outcome.name() + " — " + result(outcome);
    }

    /**
     * The colour of a synchronization result: green for a successful upload, amber when the user should
     * pay attention (a duplicate file or rate limiting), rose red for everything else that failed.
     */
    static LogLevel logLevel(SyncOutcome outcome) {
        if (!outcome.success()) {
            return Integer.valueOf(TOO_MANY_REQUESTS).equals(outcome.status())
                    ? LogLevel.ATTENTION
                    : LogLevel.ERROR;
        }
        return Integer.valueOf(CONFLICT).equals(outcome.status())
                ? LogLevel.ATTENTION
                : LogLevel.SUCCESS;
    }

    static String result(SyncOutcome outcome) {
        if (!outcome.success()) {
            return MessageError.SYNC_FAILURE_PREFIX + failureReason(outcome.message());
        }
        if (Integer.valueOf(CONFLICT).equals(outcome.status())) {
            return MessageError.SYNC_DUPLICATE;
        }
        if (outcome.updatedCount() == null) {
            return outcome.status() == null
                    ? MessageError.SYNC_SUCCESS
                    : MessageError.SYNC_SUCCESS + " (HTTP " + outcome.status() + ")";
        }
        StringBuilder message = new StringBuilder(outcome.updatedCount() == 0
                ? MessageError.SYNC_SUCCESS_NO_CHANGES
                : String.format(MessageError.SYNC_SUCCESS_UPDATED, outcome.updatedCount()));
        appendScanInfo(message, outcome.scanTimestamp(), outcome.at());
        return message.toString();
    }

    private static void appendScanInfo(StringBuilder message, Instant scanTimestamp, Instant reference) {
        if (scanTimestamp == null) {
            return;
        }
        String formatted = SCAN_TIME_FORMAT.format(scanTimestamp.atZone(ZoneOffset.UTC));
        message.append(String.format(MessageError.SYNC_SCAN_TIME, formatted));
        if (reference != null && scanTimestamp.isBefore(reference.minus(STALE_SCAN_THRESHOLD))) {
            message.append(MessageError.SYNC_SCAN_STALE);
        }
    }

    /**
     * The reason to show for a failed synchronization: what the server said, or a generic message when
     * it said nothing. Stated once, so the red error area and the scrolling log cannot drift apart.
     */
    private static String failureReason(String message) {
        return message == null || message.isBlank() ? MessageError.SYNC_FAILED : message;
    }

    /**
     * Picks the game folder. Any level is accepted - the game folder, WTF or Account - because the
     * scanner walks up to the folder that actually holds the accounts.
     */
    private void chooseGameFolder() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Выберите папку игры");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);

        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        Path gameFolder = AccountScanner.toGameFolder(chooser.getSelectedFile().toPath());
        gamePathField.setText(gameFolder.toString());
        refreshAccounts(null);
        // Picking a folder is a committed change and must not wait for the save delay: the value came
        // from the dialog, so the user is not going to keep typing into the field.
        flushPendingSave();
    }

    /** Rebuilds the account list, keeping the given account selected when it is still available. */
    private void refreshAccounts(String preferred) {
        accountsPath = gamePathField.getText();
        AccountScanner.FolderScan scan = AccountScanner.scan(AccountScanner.parse(accountsPath));
        List<String> accounts = scan.accounts();
        folderScan = scan;

        // Rebuilding the model fires selection events; they are not user edits and must not be saved.
        loading = true;
        try {
            accountBox.removeAllItems();
            accounts.forEach(accountBox::addItem);

            if (preferred != null && accounts.contains(preferred)) {
                accountBox.setSelectedItem(preferred);
            } else if (!accounts.isEmpty()) {
                accountBox.setSelectedIndex(0);
            }
        } finally {
            loading = false;
        }
    }

    private String selectedAccount() {
        Object selected = accountBox.getSelectedItem();
        return selected == null ? "" : selected.toString();
    }

    private void fillFields(Config config) {
        keyField.setText(config.getKey());
        gamePathField.setText(config.getGamePath());
        refreshAccounts(config.getAccount());
        priceScheduleField.setText(text(config.getSchedulePriceDelay()));
        historyScheduleField.setText(text(config.getScheduleHistoryDelay()));
    }

    private static String text(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private void buildLayout() {
        Container contentPane = frame.getContentPane();
        contentPane.setLayout(new BorderLayout(8, 8));

        contentPane.add(buildFieldsPanel(), BorderLayout.NORTH);
        contentPane.add(buildLogPanel(), BorderLayout.CENTER);
        contentPane.add(buildBottomPanel(), BorderLayout.SOUTH);
    }

    private JPanel buildFieldsPanel() {
        UiTheme theme = ThemeManager.current();
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(theme.windowBackground());
        panel.setBorder(theme.sectionBorder("Настройки"));
        styleControls(theme, keyField, gamePathField, accountBox, priceScheduleField,
                historyScheduleField, browseButton, syncButton);

        stylePrimaryButton(syncButton, theme);
        styleSecondaryButton(browseButton, theme);

        addRow(panel, 0, "Ключ синхронизации:", 'K', keyField, null);
        addRow(panel, 1, "Папка игры:", 'P', gamePathField, browseButton);
        addRow(panel, 2, "Аккаунт:", 'A', accountBox, null);
        addRow(panel, 3, "Интервал синхронизации цен, сек:", 'C', priceScheduleField, null);
        addRow(panel, 4, "Интервал синхронизации лотов, сек:", 'L', historyScheduleField, null);

        // IDEA uses plain text labels, no etched borders and flat buttons. Explicit styling avoids
        // the platform L&F overriding UIManager defaults after the theme is installed. This runs after
        // addRow(), which is what actually creates the labels.
        for (Component component : panel.getComponents()) {
            if (component instanceof JLabel label) {
                label.setForeground(theme.textColor());
                label.setFont(theme.uiFont());
            }
        }

        return panel;
    }

    private void addRow(JPanel panel, int row, String label, char mnemonic,
            JComponent field, JComponent trailing) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.insets = new Insets(4, 6, 4, 6);
        constraints.anchor = GridBagConstraints.WEST;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.gridy = row;

        JLabel caption = new JLabel(label);
        // Associates the caption with its field for assistive technologies and lets a keyboard
        // user jump straight to it with Alt+mnemonic (WCAG SC 1.3.1, 2.1.1).
        caption.setLabelFor(field);
        caption.setDisplayedMnemonic(mnemonic);
        constraints.gridx = 0;
        constraints.weightx = 0;
        panel.add(caption, constraints);

        constraints.gridx = 1;
        constraints.weightx = 1;
        panel.add(field, constraints);

        if (trailing != null) {
            constraints.gridx = 2;
            constraints.weightx = 0;
            panel.add(trailing, constraints);
        }
    }

    private JScrollPane buildLogPanel() {
        UiTheme theme = ThemeManager.current();
        logArea.setEditable(false);
        logArea.setFont(theme.logFont());
        logArea.setBackground(theme.fieldBackground());
        logArea.setForeground(theme.textColor());
        logArea.setBorder(new EmptyBorder(4, 6, 4, 6));
        // A JTextPane wraps at the width of its scroll pane; a larger preferred size keeps long
        // messages readable without forcing a horizontal scrollbar.
        logArea.setPreferredSize(new Dimension(620, 220));

        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBackground(theme.windowBackground());
        scrollPane.getViewport().setBackground(theme.fieldBackground());
        scrollPane.setBorder(theme.sectionBorder("Статус синхронизации"));
        return scrollPane;
    }

    private JPanel buildBottomPanel() {
        UiTheme theme = ThemeManager.current();
        errorArea.setEditable(false);
        errorArea.setOpaque(false);
        errorArea.setForeground(LogLevel.ERROR.color());
        errorArea.setFont(theme.uiFont());
        errorArea.setLineWrap(true);
        errorArea.setWrapStyleWord(true);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setBackground(theme.windowBackground());
        stylePrimaryButton(syncButton, theme);
        buttons.add(syncButton);

        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.setBackground(theme.windowBackground());
        // BorderLayout only puts space between its regions, never around them, so without this the
        // buttons and the error text sit flush against the bottom and right edges of the window.
        panel.setBorder(new EmptyBorder(0, 10, 8, 10));
        panel.add(errorArea, BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    /** Applies the active theme to every control, so a new theme needs no changes in this class. */
    private static void styleControls(UiTheme theme, JComponent... controls) {
        for (JComponent control : controls) {
            control.setBackground(theme.fieldBackground());
            control.setForeground(theme.textColor());
            control.setFont(theme.uiFont());
            control.setBorder(BorderFactory.createLineBorder(theme.borderColor()));
        }
    }

    /** The primary action is the blue accent seen in the reference dialog. */
    private static void stylePrimaryButton(JButton button, UiTheme theme) {
        styleButton(button, theme, theme.accentColor(), theme.onAccentColor(), true);
    }

    /** Secondary actions stay flat and pale, like «Cancel» and «Apply» in the reference. */
    private static void styleSecondaryButton(JButton button, UiTheme theme) {
        styleButton(button, theme, theme.fieldBackground(), theme.textColor(), false);
    }

    private static void styleButton(JButton button, UiTheme theme, Color background,
            Color foreground, boolean primary) {
        button.setBackground(background);
        button.setForeground(foreground);
        button.setFont(theme.uiFont());
        // 8px of padding puts the secondary button over the 40px hit-area guideline; the primary
        // button is already tall enough from the log panel's bottom row.
        Border padding = BorderFactory.createEmptyBorder(8, 14, 8, 14);
        button.setBorder(primary ? padding : BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(theme.borderColor()), padding));
        button.setFocusPainted(false);
        // setFocusPainted(false) hides the OS focus ring, so drawing one explicitly keeps the
        // keyboard focus visible without resorting to a native-looking button.
        button.addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent e) {
                button.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(theme.accentColor(), 2), padding));
            }

            @Override
            public void focusLost(FocusEvent e) {
                button.setBorder(primary ? padding : BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(theme.borderColor()), padding));
            }
        });
    }

    /** Treats any change of a field document as an edit that is to be committed once it settles. */
    private final class EditWatcher implements DocumentListener {

        @Override
        public void insertUpdate(DocumentEvent e) {
            scheduleSave();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            scheduleSave();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
            scheduleSave();
        }
    }

    private static void onEventDispatchThread(Runnable task) {
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }
}
