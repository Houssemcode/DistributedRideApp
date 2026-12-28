package client;

import common.Driver;
import common.FeedbackType;
import common.Passenger;
import common.RideMode;
import common.RideOption;
import common.RideRequest;
import common.RideStatus;
import common.RideType;
import common.UserSession;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Passenger view: Dashboard (with 2.5s auto-refresh), Account, booking steps (S1 -> S2 -> S3 -> Review),
 * confirmation ("Ride successfully booked."), and post-ride feedback.
 */
public final class PassengerPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final String CARD_HOME = "HOME";
    private static final String CARD_ACCOUNT = "ACCOUNT";
    private static final String CARD_OPTIONS = "OPTIONS";
    private static final String CARD_DRIVERS = "DRIVERS";
    private static final String CARD_PICKUP = "PICKUP";
    private static final String CARD_REVIEW = "REVIEW";
    private static final String CARD_CONFIRMED = "CONFIRMED";
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final transient RmiClientConnector connector;
    private final transient Runnable onLogout;
    private final transient Runnable onCloseApp;

    private final CardLayout subCards = new CardLayout();
    private final JPanel content = new JPanel(subCards);
    private UserSession session;
    private String activeCard = CARD_HOME;

    // Header & home
    private final JLabel welcomeLabel = new JLabel("Welcome");
    private final JLabel lastRideLabel = new JLabel("No rides booked yet.");
    private final DefaultTableModel historyModel = UiHelpers.createReadOnlyModel(
            "Ride ID", "Driver", "Vehicle", "Type", "Mode", "Pickup", "Time",
            "Fare (DZD)", "Status", "My Feedback", "Driver Feedback");
    private final JTable historyTable = new JTable(historyModel);
    private transient List<RideRequest> historyList = new ArrayList<>();
    private final transient UiHelpers.FeedbackBar feedbackBar = UiHelpers.createFeedbackBar(this::handleSubmitFeedback);
    private RideRequest feedbackRide;

    // Account
    private final JPanel accountBox = UiHelpers.createFormPanel();

    // Step 1: Options (Server 1)
    private final JPanel optionsPanel = new JPanel(new GridLayout(1, 0, 10, 10));
    private final JTextField paxField = new JTextField("1", 5);
    private transient List<RideOption> fetchedOptions = new ArrayList<>();
    private RideType selectedRideType = RideType.STANDARD;
    private final JButton findDriversBtn = new JButton("Find Available Drivers");

    // Step 2: Drivers (Server 2)
    private final JLabel driversSummaryLabel = new JLabel("");
    private final JPanel driversListPanel = new JPanel();
    private RideOption confirmedOption;

    // Step 3: Ride mode & pickup (Server 3)
    private final JLabel modeLabel = new JLabel("");
    private final JLabel chosenDriverLabel = new JLabel("");
    private final JTextField pickupField = new JTextField(24);
    private final JLabel timePromptLabel = new JLabel("Desired Pickup Time:");
    private final JTextField scheduledTimeField = new JTextField(24);
    private Driver selectedDriver;
    private RideMode rideMode = RideMode.INSTANT;

    // Step 4 & confirmation
    private final JPanel reviewBox = UiHelpers.createFormPanel();
    private final JButton confirmBtn = new JButton("Confirm Booking");
    private final JLabel confirmedLabel = new JLabel("");

    // Auto-refresh timer (2.5 s)
    private final Timer refreshTimer;
    private final AtomicBoolean refreshInFlight = new AtomicBoolean(false);

    public PassengerPanel(RmiClientConnector connector, Runnable onLogout, Runnable onCloseApp) {
        this.connector = connector;
        this.onLogout = onLogout;
        this.onCloseApp = onCloseApp;

        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        add(buildHeader(), BorderLayout.NORTH);

        content.add(buildHomeCard(), CARD_HOME);
        content.add(buildAccountCard(), CARD_ACCOUNT);
        content.add(buildOptionsCard(), CARD_OPTIONS);
        content.add(buildDriversCard(), CARD_DRIVERS);
        content.add(buildPickupCard(), CARD_PICKUP);
        content.add(buildReviewCard(), CARD_REVIEW);
        content.add(buildConfirmedCard(), CARD_CONFIRMED);
        add(content, BorderLayout.CENTER);

        refreshTimer = new Timer(2500, e -> {
            if (session != null && CARD_HOME.equals(activeCard)) {
                refreshDashboard(true);
            }
        });
    }

    public void loadSession(UserSession userSession) {
        this.session = userSession;
        welcomeLabel.setText("Welcome, " + userSession.getFullName() + "!");
        showCard(CARD_HOME);
        refreshDashboard(false);
        refreshTimer.start();
    }

    public void stopPolling() {
        refreshTimer.stop();
        session = null;
    }

    private JPanel buildHeader() {
        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.setBorder(BorderFactory.createEtchedBorder());
        bar.add(welcomeLabel, BorderLayout.WEST);

        JButton accountBtn = new JButton("Account");
        JButton refreshBtn = new JButton("Refresh");
        JButton logoutBtn = new JButton("Logout");
        accountBtn.addActionListener(e -> openAccount());
        refreshBtn.addActionListener(e -> refreshDashboard(false));
        logoutBtn.addActionListener(e -> {
            stopPolling();
            onLogout.run();
        });

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        right.add(accountBtn);
        right.add(refreshBtn);
        right.add(logoutBtn);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildHomeCard() {
        JPanel home = new JPanel(new BorderLayout(8, 8));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        JPanel lastRidePanel = UiHelpers.createTitledPanel("Last Ride Status");
        lastRidePanel.add(lastRideLabel, BorderLayout.CENTER);
        top.add(lastRidePanel, BorderLayout.CENTER);

        JButton prefBtn = new JButton("Enter your preference for this ride!");
        prefBtn.addActionListener(e -> startPreferenceFlow(prefBtn));
        top.add(prefBtn, BorderLayout.EAST);
        home.add(top, BorderLayout.NORTH);

        JPanel historyPanel = UiHelpers.createTitledPanel("Ride History");
        historyTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        historyTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateFeedbackBar();
            }
        });
        historyPanel.add(new JScrollPane(historyTable), BorderLayout.CENTER);
        home.add(historyPanel, BorderLayout.CENTER);
        home.add(feedbackBar.getPanel(), BorderLayout.SOUTH);
        return home;
    }

    private JPanel buildAccountCard() {
        JPanel panel = UiHelpers.createTitledPanel("Personal Account Information");
        panel.add(new JScrollPane(accountBox), BorderLayout.CENTER);
        JButton back = new JButton("Return to Home");
        back.addActionListener(e -> showCard(CARD_HOME));
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(back);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildOptionsCard() {
        JPanel panel = UiHelpers.createTitledPanel("Step 1 — Ride Preferences (Server 1)");
        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.add(optionsPanel, BorderLayout.CENTER);

        JPanel paxRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        paxRow.add(new JLabel("Desired Number of Passengers:"));
        paxRow.add(paxField);
        center.add(paxRow, BorderLayout.SOUTH);
        panel.add(center, BorderLayout.CENTER);

        JButton cancel = new JButton("Cancel & Return Home");
        cancel.addActionListener(e -> showCard(CARD_HOME));
        findDriversBtn.addActionListener(e -> fetchDrivers());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(cancel);
        actions.add(findDriversBtn);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildDriversCard() {
        JPanel panel = UiHelpers.createTitledPanel("Step 2 — Select Driver (Server 2)");
        panel.add(driversSummaryLabel, BorderLayout.NORTH);

        driversListPanel.setLayout(new BoxLayout(driversListPanel, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(driversListPanel);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        panel.add(scroll, BorderLayout.CENTER);

        JButton back = new JButton("Back to Preferences");
        back.addActionListener(e -> showCard(CARD_OPTIONS));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actions.add(back);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildPickupCard() {
        JPanel panel = UiHelpers.createTitledPanel("Step 3 — Ride Mode & Pickup Details (Server 3)");
        panel.add(modeLabel, BorderLayout.NORTH);

        JPanel form = UiHelpers.createFormPanel();
        UiHelpers.addFormRow(form, 0, "Selected Driver:", chosenDriverLabel);
        UiHelpers.addFormRow(form, 1, "Pickup Location:", pickupField);
        UiHelpers.addFormRow(form, 2, timePromptLabel, scheduledTimeField);
        panel.add(form, BorderLayout.CENTER);

        JButton back = new JButton("Back to Drivers");
        JButton cancel = new JButton("Return Home");
        JButton review = new JButton("Review Ride Request");
        back.addActionListener(e -> showCard(CARD_DRIVERS));
        cancel.addActionListener(e -> showCard(CARD_HOME));
        review.addActionListener(e -> proceedToReview());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(back);
        actions.add(cancel);
        actions.add(review);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildReviewCard() {
        JPanel panel = UiHelpers.createTitledPanel("Step 4 — Review & Confirm");
        panel.add(new JScrollPane(reviewBox), BorderLayout.CENTER);

        JButton edit = new JButton("Edit Ride Request");
        JButton home = new JButton("Return to Home Page");
        JButton close = new JButton("Close");
        edit.addActionListener(e -> showCard(CARD_PICKUP));
        home.addActionListener(e -> showCard(CARD_HOME));
        close.addActionListener(e -> {
            stopPolling();
            onCloseApp.run();
        });
        confirmBtn.addActionListener(e -> handleConfirmBooking());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(edit);
        actions.add(home);
        actions.add(close);
        actions.add(confirmBtn);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildConfirmedCard() {
        JPanel panel = UiHelpers.createTitledPanel("Confirmation");
        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Ride successfully booked.");
        title.setAlignmentX(CENTER_ALIGNMENT);
        confirmedLabel.setAlignmentX(CENTER_ALIGNMENT);
        center.add(Box.createVerticalGlue());
        center.add(title);
        center.add(Box.createVerticalStrut(10));
        center.add(confirmedLabel);
        center.add(Box.createVerticalGlue());
        panel.add(center, BorderLayout.CENTER);

        JButton home = new JButton("Return to Home Page");
        JButton close = new JButton("Close");
        home.addActionListener(e -> {
            showCard(CARD_HOME);
            refreshDashboard(false);
        });
        close.addActionListener(e -> {
            stopPolling();
            onCloseApp.run();
        });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER));
        actions.add(home);
        actions.add(close);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private void refreshDashboard(boolean silentOnError) {
        if (session == null || !refreshInFlight.compareAndSet(false, true)) {
            return;
        }
        String passengerId = session.getUserId();
        UiHelpers.runAsync(this,
                () -> connector.getRideManagementService().getPassengerRideHistory(passengerId),
                history -> {
                    if (session == null) {
                        return;
                    }
                    updateHistoryTable(history);
                    RideRequest last = historyList.isEmpty() ? null : historyList.get(historyList.size() - 1);
                    updateLastRideLabel(last);
                    updateFeedbackBar();
                },
                () -> refreshInFlight.set(false),
                !silentOnError);
    }

    private void updateHistoryTable(List<RideRequest> history) {
        String selectedId = UiHelpers.getSelectedId(historyTable);
        historyList = history == null ? new ArrayList<>() : history;
        historyModel.setRowCount(0);
        int restoreRow = -1;
        for (int i = historyList.size() - 1; i >= 0; i--) {
            RideRequest r = historyList.get(i);
            int idx = historyModel.getRowCount();
            historyModel.addRow(new Object[]{
                    r.getRideId(), r.getDriverName(), r.getDriverVehicleType(),
                    r.getRideType(), r.getRideMode(), r.getPickupLocation(),
                    r.getScheduledPickupTime() == null || r.getScheduledPickupTime().isBlank()
                            ? "Immediate" : r.getScheduledPickupTime(),
                    String.format("%.2f", r.getEstimatedPrice()), r.getStatus(),
                    r.getPassengerFeedback() == null ? "Pending" : r.getPassengerFeedback(),
                    r.getDriverFeedback() == null ? "Pending" : r.getDriverFeedback()
            });
            if (r.getRideId().equals(selectedId)) {
                restoreRow = idx;
            }
        }
        if (restoreRow >= 0) {
            historyTable.setRowSelectionInterval(restoreRow, restoreRow);
        }
    }

    private void updateLastRideLabel(RideRequest last) {
        if (last == null) {
            lastRideLabel.setText("No rides booked yet. Click the preference button to book one.");
            return;
        }
        lastRideLabel.setText(String.format(
                "[%s] Ride %s with %s (%s, %s) — Pickup: %s | Fare: %.2f DZD",
                last.getStatus(), last.getRideId(), last.getDriverName(),
                last.getRideType(), last.getRideMode(), last.getPickupLocation(), last.getEstimatedPrice()));
    }

    private void updateFeedbackBar() {
        RideRequest target = null;
        String selectedId = UiHelpers.getSelectedId(historyTable);
        if (selectedId != null) {
            for (RideRequest r : historyList) {
                if (selectedId.equals(r.getRideId())
                        && r.getStatus() == RideStatus.COMPLETED && r.getPassengerFeedback() == null) {
                    target = r;
                    break;
                }
            }
        }
        if (target == null) {
            for (int i = historyList.size() - 1; i >= 0; i--) {
                RideRequest r = historyList.get(i);
                if (r.getStatus() == RideStatus.COMPLETED && r.getPassengerFeedback() == null) {
                    target = r;
                    break;
                }
            }
        }
        feedbackRide = target;
        if (target == null) {
            feedbackBar.hide();
        } else {
            feedbackBar.showFor("Feedback for ride " + target.getRideId() + " (" + target.getDriverName() + "):");
        }
    }

    private void handleSubmitFeedback() {
        if (feedbackRide == null) {
            return;
        }
        FeedbackType chosen = feedbackBar.getSelectedFeedback();
        String rideId = feedbackRide.getRideId();
        feedbackBar.getSubmitButton().setEnabled(false);
        UiHelpers.runAsync(this,
                () -> connector.getRideManagementService().submitPassengerFeedback(rideId, chosen),
                ok -> {
                    UiHelpers.showInfo(this, "Feedback Saved",
                            "Saved " + chosen + " feedback on Server 3 and Server 2.");
                    refreshDashboard(false);
                },
                () -> feedbackBar.getSubmitButton().setEnabled(true));
    }

    private void openAccount() {
        if (session == null) {
            return;
        }
        String id = session.getUserId();
        UiHelpers.runAsync(this,
                () -> {
                    Passenger fresh = connector.getRideManagementService().getPassengerById(id);
                    return fresh != null ? fresh : session.getPassenger();
                },
                p -> {
                    accountBox.removeAll();
                    int r = 0;
                    UiHelpers.addSummaryRow(accountBox, r++, "Account ID:", p.getId());
                    UiHelpers.addSummaryRow(accountBox, r++, "First Name:", p.getFirstName());
                    UiHelpers.addSummaryRow(accountBox, r++, "Family Name:", p.getFamilyName());
                    UiHelpers.addSummaryRow(accountBox, r++, "Phone:", p.getPhoneNumber());
                    UiHelpers.addSummaryRow(accountBox, r++, "Email:", p.getEmail());
                    UiHelpers.addSummaryRow(accountBox, r++, "Wilaya:", p.getWilaya());
                    UiHelpers.addSummaryRow(accountBox, r, "Feedback Entries:",
                            p.getFeedbackHistory().isEmpty() ? "None yet" : String.join(" | ", p.getFeedbackHistory()));
                    accountBox.revalidate();
                    accountBox.repaint();
                    showCard(CARD_ACCOUNT);
                });
    }

    private void startPreferenceFlow(JButton trigger) {
        trigger.setEnabled(false);
        UiHelpers.runAsync(this,
                () -> connector.getRideOptionService().getRideOptions(1),
                options -> {
                    fetchedOptions = options;
                    renderOptions(options);
                    showCard(CARD_OPTIONS);
                },
                () -> trigger.setEnabled(true));
    }

    private void renderOptions(List<RideOption> options) {
        optionsPanel.removeAll();
        ButtonGroup group = new ButtonGroup();
        selectedRideType = options.isEmpty() ? RideType.STANDARD : options.get(0).getRideType();
        for (int i = 0; i < options.size(); i++) {
            RideOption opt = options.get(i);
            JPanel card = UiHelpers.createTitledPanel(opt.getRideType().getDisplayName());
            JPanel body = new JPanel();
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

            JRadioButton radio = new JRadioButton("Select " + opt.getRideType(), i == 0);
            radio.addActionListener(e -> selectedRideType = opt.getRideType());
            group.add(radio);

            body.add(radio);
            body.add(new JLabel("Estimated Price (1 pax): " + String.format("%.2f DZD", opt.getEstimatedPrice())));
            body.add(new JLabel("Travel Time: " + opt.getEstimatedTravelTimeMinutes() + " min"));
            body.add(new JLabel("Distance: " + opt.getDistanceKm() + " km"));
            body.add(new JLabel("Max Passengers: " + opt.getMaxPassengers()));
            body.add(new JLabel(opt.getDescription()));
            card.add(body, BorderLayout.CENTER);
            optionsPanel.add(card);
        }
        optionsPanel.revalidate();
        optionsPanel.repaint();
    }

    private void fetchDrivers() {
        int pax;
        try {
            pax = ValidationUtils.parsePositiveInt(paxField.getText(), "Desired number of passengers");
            for (RideOption o : fetchedOptions) {
                if (o.getRideType() == selectedRideType && pax > o.getMaxPassengers()) {
                    throw new IllegalArgumentException(
                            selectedRideType + " supports up to " + o.getMaxPassengers() + " passengers.");
                }
            }
        } catch (IllegalArgumentException ex) {
            UiHelpers.showError(this, ex.getMessage());
            return;
        }

        findDriversBtn.setEnabled(false);
        UiHelpers.runAsync(this,
                () -> {
                    RideOption opt = connector.getRideOptionService().getRideOptionByType(selectedRideType, pax);
                    if (opt == null) {
                        throw new IllegalStateException("No ride option available for " + pax + " passengers.");
                    }
                    confirmedOption = opt;
                    return connector.getDriverService().getAvailableDrivers(opt);
                },
                drivers -> {
                    renderDrivers(drivers);
                    showCard(CARD_DRIVERS);
                },
                () -> findDriversBtn.setEnabled(true));
    }

    private void renderDrivers(List<Driver> drivers) {
        driversSummaryLabel.setText(String.format(
                "%d drivers for %s (%d pax) — Est. Fare: %.2f DZD, %d min, %.1f km",
                drivers.size(), confirmedOption.getRideType(), confirmedOption.getPassengerCount(),
                confirmedOption.getEstimatedPrice(), confirmedOption.getEstimatedTravelTimeMinutes(),
                confirmedOption.getDistanceKm()));
        driversListPanel.removeAll();
        for (Driver d : drivers) {
            JPanel row = UiHelpers.createTitledPanel(d.getFullName() + " — " + d.getAvailabilityStatus());
            JLabel avatar = new JLabel();
            RmiClientConnector.applyAvatar(avatar, d.getProfilePicture(), 64);
            row.add(avatar, BorderLayout.WEST);

            JPanel info = new JPanel();
            info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
            info.add(new JLabel("Vehicle: " + d.getVehicleType() + " (" + d.getRideType()
                    + ", max " + d.getMaxPassengers() + " pax)"));
            info.add(new JLabel("ETA: " + d.getEstimatedArrivalMinutes() + " min | Wilaya: " + d.getWilaya()));
            row.add(info, BorderLayout.CENTER);

            JButton selectBtn = new JButton("Select Driver");
            selectBtn.addActionListener(e -> selectDriver(d, selectBtn));
            row.add(selectBtn, BorderLayout.EAST);

            driversListPanel.add(row);
            driversListPanel.add(Box.createVerticalStrut(6));
        }
        driversListPanel.revalidate();
        driversListPanel.repaint();
    }

    private void selectDriver(Driver driver, JButton trigger) {
        trigger.setEnabled(false);
        UiHelpers.runAsync(this,
                () -> connector.getRideManagementService().determineRideMode(driver.getId()),
                mode -> {
                    rideMode = mode;
                    selectedDriver = driver;
                    boolean instant = mode == RideMode.INSTANT;
                    modeLabel.setText(instant
                            ? "Mode: Instant Ride (enter pickup location)"
                            : "Mode: Scheduled Ride (enter pickup location and desired time)");
                    chosenDriverLabel.setText(driver.getFullName() + " — " + driver.getVehicleType()
                            + " (ETA: " + driver.getEstimatedArrivalMinutes() + " min)");
                    timePromptLabel.setVisible(!instant);
                    scheduledTimeField.setVisible(!instant);
                    if (!instant && scheduledTimeField.getText().isBlank()) {
                        scheduledTimeField.setText(LocalDateTime.now().plusHours(1).format(TIME_FMT));
                    }
                    showCard(CARD_PICKUP);
                },
                () -> trigger.setEnabled(true));
    }

    private void proceedToReview() {
        try {
            String pickup = ValidationUtils.requireNonEmpty(pickupField.getText(), "Pickup location");
            String time = rideMode == RideMode.SCHEDULED
                    ? ValidationUtils.requireNonEmpty(scheduledTimeField.getText(), "Desired pickup time") : "";

            reviewBox.removeAll();
            int r = 0;
            UiHelpers.addSummaryRow(reviewBox, r++, "Passenger:",
                    session.getFullName() + " (" + session.getPhoneNumber() + ")");
            UiHelpers.addSummaryRow(reviewBox, r++, "Driver:",
                    selectedDriver.getFullName() + " — " + selectedDriver.getVehicleType());
            UiHelpers.addSummaryRow(reviewBox, r++, "Ride Type:", confirmedOption.getRideType().getDisplayName());
            UiHelpers.addSummaryRow(reviewBox, r++, "Ride Mode:", rideMode.getDisplayName());
            UiHelpers.addSummaryRow(reviewBox, r++, "Passengers:", String.valueOf(confirmedOption.getPassengerCount()));
            UiHelpers.addSummaryRow(reviewBox, r++, "Estimated Price:",
                    String.format("%.2f DZD", confirmedOption.getEstimatedPrice()));
            UiHelpers.addSummaryRow(reviewBox, r++, "Travel Time:",
                    confirmedOption.getEstimatedTravelTimeMinutes() + " min");
            UiHelpers.addSummaryRow(reviewBox, r++, "Distance:", confirmedOption.getDistanceKm() + " km");
            UiHelpers.addSummaryRow(reviewBox, r++, "Pickup Location:", pickup);
            if (rideMode == RideMode.SCHEDULED) {
                UiHelpers.addSummaryRow(reviewBox, r, "Desired Pickup Time:", time);
            }
            reviewBox.revalidate();
            reviewBox.repaint();
            showCard(CARD_REVIEW);
        } catch (IllegalArgumentException ex) {
            UiHelpers.showError(this, ex.getMessage());
        }
    }

    private void handleConfirmBooking() {
        RideRequest req = new RideRequest();
        req.setPassengerId(session.getUserId());
        req.setDriverId(selectedDriver.getId());
        req.setRideType(confirmedOption.getRideType());
        req.setRideMode(rideMode);
        req.setPassengerCount(confirmedOption.getPassengerCount());
        req.setEstimatedPrice(confirmedOption.getEstimatedPrice());
        req.setEstimatedTravelTimeMinutes(confirmedOption.getEstimatedTravelTimeMinutes());
        req.setDistanceKm(confirmedOption.getDistanceKm());
        req.setPickupLocation(pickupField.getText().trim());
        req.setScheduledPickupTime(rideMode == RideMode.SCHEDULED ? scheduledTimeField.getText().trim() : "");

        confirmBtn.setEnabled(false);
        UiHelpers.runAsync(this,
                () -> connector.getRideManagementService().bookRide(req),
                saved -> {
                    confirmedLabel.setText(String.format("Ride %s with %s (%s, %s) — Pickup: %s",
                            saved.getRideId(), saved.getDriverName(), saved.getRideType(),
                            saved.getRideMode(), saved.getPickupLocation()));
                    pickupField.setText("");
                    showCard(CARD_CONFIRMED);
                },
                () -> confirmBtn.setEnabled(true));
    }

    private void showCard(String name) {
        activeCard = name;
        subCards.show(content, name);
    }
}
