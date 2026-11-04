package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import javax.swing.*;
import javax.swing.text.BadLocationException;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * The client window: editable settings, a manual synchronization button and a status log.
 *
 * Every public method is safe to call from any thread - the components are only ever touched on
 * the event dispatch thread.
 */
@Slf4j
public class MainFrame implements SyncStatusListener {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int LOG_LINE_LIMIT = 500;
    private static final int ERROR_ROWS = 4;

    private final JFrame frame = new JFrame("WoW Sirus Auction Client");

    private final JTextField keyField = new JTextField();
    private final JTextField gamePathField = new JTextField();
    private final JComboBox<String> accountBox = new JComboBox<>();
    private final JTextField priceScheduleField = new JTextField();
    private final JTextField historyScheduleField = new JTextField();

    private final JTextArea logArea = new JTextArea();
    private final JTextArea errorArea = new JTextArea(ERROR_ROWS, 1);

    private final JButton saveButton = new JButton("Сохранить");
    private final JButton syncButton = new JButton("Синхронизация");
    private final JButton browseButton = new JButton("Обзор..");

    private final Config config;

    private Runnable saveAction = () -> { };
    private Runnable syncAction = () -> { };

    /** True while the error area shows a synchronization failure rather than a settings error. */
    private boolean syncErrorVisible;

    public MainFrame(Config config) {
        this.config = config;

        fillFields(config);
        buildLayout();

        saveButton.addActionListener(e -> saveAction.run());
        syncButton.addActionListener(e -> syncAction.run());
        browseButton.addActionListener(e -> chooseGameFolder());
        // A folder typed by hand takes effect as well, but only once the field is left, so that the
        // disk is not scanned on every keystroke.
        gamePathField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                refreshAccounts(selectedAccount());
            }
        });

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(660, 480);
        frame.setMinimumSize(new Dimension(520, 360));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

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

    public void showConfigErrors(List<String> errors) {
        onEventDispatchThread(() -> {
            syncErrorVisible = false;
            errorArea.setText(String.join(System.lineSeparator(), errors));
        });
    }

    public void appendLog(String message) {
        onEventDispatchThread(() -> appendLine(message));
    }

    @Override
    public void onSync(SyncOutcome outcome) {
        appendLog(describe(outcome));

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
        onEventDispatchThread(() -> {
            syncErrorVisible = true;
            errorArea.setText(message);
        });
    }

    /** Clears the error area only when it holds a synchronization error, never a settings error. */
    private void clearSyncError() {
        onEventDispatchThread(() -> {
            if (!syncErrorVisible) {
                return;
            }
            syncErrorVisible = false;
            errorArea.setText("");
        });
    }

    private void appendLine(String message) {
        logArea.append(message + System.lineSeparator());
        trimLog();
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private void trimLog() {
        int excess = logArea.getLineCount() - LOG_LINE_LIMIT;
        if (excess <= 0) {
            return;
        }
        try {
            logArea.replaceRange("", 0, logArea.getLineEndOffset(excess - 1));
        } catch (BadLocationException e) {
            log.warn("Cannot trim the log view", e);
        }
    }

    private String describe(SyncOutcome outcome) {
        String time = TIME_FORMAT.format(LocalDateTime.ofInstant(outcome.at(), ZoneId.systemDefault()));
        return time + "  " + outcome.name() + " — " + result(outcome);
    }

    private String result(SyncOutcome outcome) {
        if (!outcome.success()) {
            String reason = outcome.message() == null || outcome.message().isBlank()
                    ? MessageError.SYNC_FAILED
                    : outcome.message();
            return MessageError.SYNC_FAILURE_PREFIX + reason;
        }
        return outcome.status() == null
                ? MessageError.SYNC_SUCCESS
                : MessageError.SYNC_SUCCESS + " (HTTP " + outcome.status() + ")";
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
    }

    /** Rebuilds the account list, keeping the given account selected when it is still available. */
    private void refreshAccounts(String preferred) {
        List<String> accounts = AccountScanner.findAccounts(AccountScanner.parse(gamePathField.getText()));

        accountBox.removeAllItems();
        accounts.forEach(accountBox::addItem);

        if (preferred != null && accounts.contains(preferred)) {
            accountBox.setSelectedItem(preferred);
        } else if (!accounts.isEmpty()) {
            accountBox.setSelectedIndex(0);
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
        contentPane.add(buildButtonsPanel(), BorderLayout.SOUTH);
    }

    private JPanel buildFieldsPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Настройки"));

        addRow(panel, 0, "Ключ синхронизации:", keyField, null);
        addRow(panel, 1, "Папка игры:", gamePathField, browseButton);
        addRow(panel, 2, "Аккаунт:", accountBox, null);
        addRow(panel, 3, "Интервал синхронизации цен, сек:", priceScheduleField, null);
        addRow(panel, 4, "Интервал синхронизации лотов, сек:", historyScheduleField, null);

        return panel;
    }

    private void addRow(JPanel panel, int row, String label, JComponent field, JComponent trailing) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.insets = new Insets(4, 6, 4, 6);
        constraints.anchor = GridBagConstraints.WEST;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.gridy = row;

        constraints.gridx = 0;
        constraints.weightx = 0;
        panel.add(new JLabel(label), constraints);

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
        logArea.setEditable(false);
        // Lines wrap to the width of the window instead of producing a horizontal scrollbar.
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Статус синхронизации"));
        return scrollPane;
    }

    private JPanel buildButtonsPanel() {
        errorArea.setEditable(false);
        errorArea.setOpaque(false);
        errorArea.setForeground(Color.RED);
        errorArea.setLineWrap(true);
        errorArea.setWrapStyleWord(true);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(saveButton);
        buttons.add(syncButton);

        JPanel panel = new JPanel(new BorderLayout(0, 4));
        // BorderLayout only puts space between its regions, never around them, so without this the
        // buttons and the error text sit flush against the bottom and right edges of the window.
        panel.setBorder(BorderFactory.createEmptyBorder(0, 10, 8, 10));
        panel.add(errorArea, BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private static void onEventDispatchThread(Runnable task) {
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }
}
