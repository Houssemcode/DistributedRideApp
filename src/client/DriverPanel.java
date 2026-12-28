package client;

import common.Driver;
import common.FeedbackType;
import common.RideRequest;
import common.RideStatus;
import common.UserSession;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Driver view: profile/availability header, incoming requests (2.5s auto-refresh),
 * Accept/Reject, Mark Completed, ride history, and post-ride feedback.
 */
public final class DriverPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final transient RmiClientConnector connector;
    private final transient Runnable onLogout;
    private UserSession session;
    private Driver currentDriver;

    private final JLabel avatarLabel = new JLabel();
    private final JLabel welcomeLabel = new JLabel("Driver Dashboard");
    private final JLabel infoLabel = new JLabel("");
    private final JButton availabilityBtn = new JButton("Available");

    private final DefaultTableModel requestsModel = UiHelpers.createReadOnlyModel(
            "Ride ID", "Passenger", "Phone", "Type", "Mode", "Pickup",
            "Scheduled Time", "Pax", "Fare (DZD)", "Status");
    private final JTable requestsTable = new JTable(requestsModel);
    private final JButton acceptBtn = new JButton("Accept Ride");
    private final JButton rejectBtn = new JButton("Reject Ride");

    private final DefaultTableModel historyModel = UiHelpers.createReadOnlyModel(
            "Ride ID", "Passenger", "Phone", "Type", "Mode", "Pickup",
            "Scheduled Time", "Fare (DZD)", "Status", "Passenger Feedback", "My Feedback");
    private final JTable historyTable = new JTable(historyModel);
    private final JButton completeBtn = new JButton("Mark Completed");
    private transient List<RideRequest> historyList = new ArrayList<>();

    private final transient UiHelpers.FeedbackBar feedbackBar = UiHelpers.createFeedbackBar(this::handleSubmitFeedback);
    private RideRequest feedbackRide;

    private final Timer pollTimer;
    private final AtomicBoolean pollInFlight = new AtomicBoolean(false);

    public DriverPanel(RmiClientConnector connector, Runnable onLogout) {
        this.connector = connector;
        this.onLogout = onLogout;

        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        add(buildHeader(), BorderLayout.NORTH);
        add(buildTables(), BorderLayout.CENTER);
        add(feedbackBar.getPanel(), BorderLayout.SOUTH);

        pollTimer = new Timer(2500, e -> {
            if (session != null) {
                refreshData(true);
            }
        });
    }

    public void loadSession(UserSession userSession) {
        this.session = userSession;
        this.currentDriver = userSession.getDriver();
        updateHeader();
        refreshData(false);
        pollTimer.start();
    }

    public void stopPolling() {
        pollTimer.stop();
        session = null;
        currentDriver = null;
    }

    private JPanel buildHeader() {
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setBorder(BorderFactory.createEtchedBorder());

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        left.add(avatarLabel);
        JPanel text = new JPanel();
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(welcomeLabel);
        text.add(infoLabel);
        left.add(text);
        bar.add(left, BorderLayout.WEST);

        availabilityBtn.addActionListener(e -> toggleAvailability());
        JButton refreshBtn = new JButton("Refresh");
        JButton logoutBtn = new JButton("Logout");
        refreshBtn.addActionListener(e -> refreshData(false));
        logoutBtn.addActionListener(e -> {
            stopPolling();
            onLogout.run();
        });

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        right.add(availabilityBtn);
        right.add(refreshBtn);
        right.add(logoutBtn);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JSplitPane buildTables() {
        JPanel reqPanel = UiHelpers.createTitledPanel("Incoming Ride Requests (Auto-refresh 2.5s)");
        acceptBtn.addActionListener(e -> decideRequest(RideStatus.ACCEPTED));
        rejectBtn.addActionListener(e -> decideRequest(RideStatus.REJECTED));
        JPanel reqActions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        reqActions.add(acceptBtn);
        reqActions.add(rejectBtn);
        reqPanel.add(reqActions, BorderLayout.NORTH);
        requestsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        requestsTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });
        reqPanel.add(new JScrollPane(requestsTable), BorderLayout.CENTER);

        JPanel histPanel = UiHelpers.createTitledPanel("Driver Ride History");
        completeBtn.addActionListener(e -> markCompleted());
        JPanel histActions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        histActions.add(completeBtn);
        histPanel.add(histActions, BorderLayout.NORTH);
        historyTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        historyTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
                updateFeedbackBar();
            }
        });
        histPanel.add(new JScrollPane(historyTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, reqPanel, histPanel);
        split.setResizeWeight(0.42);
        return split;
    }

    private void updateHeader() {
        if (currentDriver == null) {
            return;
        }
        RmiClientConnector.applyAvatar(avatarLabel, currentDriver.getProfilePicture(), 48);
        welcomeLabel.setText("Welcome, " + currentDriver.getFullName() + "!");
        infoLabel.setText(currentDriver.getVehicleType() + " (" + currentDriver.getRideType()
                + ") | " + currentDriver.getWilaya() + " | ID: " + currentDriver.getId());
        availabilityBtn.setText("Status: " + currentDriver.getAvailabilityStatus());
    }

    private record RefreshData(List<RideRequest> pending, List<RideRequest> history, Driver driver) {
    }

    private void refreshData(boolean silentOnError) {
        if (session == null || !pollInFlight.compareAndSet(false, true)) {
            return;
        }
        String driverId = session.getUserId();
        UiHelpers.runAsync(this,
                () -> {
                    var s3 = connector.getRideManagementService();
                    return new RefreshData(
                            s3.getDriverRideRequests(driverId),
                            s3.getDriverRideHistory(driverId),
                            connector.getDriverService().getDriverById(driverId));
                },
                data -> {
                    if (session == null) {
                        return;
                    }
                    if (data.driver() != null) {
                        currentDriver = data.driver();
                        updateHeader();
                    }
                    populateRequests(data.pending());
                    populateHistory(data.history());
                    updateButtons();
                    updateFeedbackBar();
                },
                () -> pollInFlight.set(false),
                !silentOnError);
    }

    private void populateRequests(List<RideRequest> pending) {
        String selectedId = UiHelpers.getSelectedId(requestsTable);
        requestsModel.setRowCount(0);
        int restoreRow = -1;
        if (pending != null) {
            for (RideRequest r : pending) {
                int idx = requestsModel.getRowCount();
                requestsModel.addRow(new Object[]{
                        r.getRideId(), r.getPassengerName(), r.getPassengerPhone(),
                        r.getRideType(), r.getRideMode(), r.getPickupLocation(),
                        r.getScheduledPickupTime() == null || r.getScheduledPickupTime().isBlank()
                                ? "Immediate" : r.getScheduledPickupTime(),
                        r.getPassengerCount(), String.format("%.2f", r.getEstimatedPrice()), r.getStatus()
                });
                if (r.getRideId().equals(selectedId)) {
                    restoreRow = idx;
                }
            }
        }
        if (restoreRow >= 0) {
            requestsTable.setRowSelectionInterval(restoreRow, restoreRow);
        } else if (requestsModel.getRowCount() > 0 && selectedId == null) {
            requestsTable.setRowSelectionInterval(0, 0);
        }
    }

    private void populateHistory(List<RideRequest> history) {
        String selectedId = UiHelpers.getSelectedId(historyTable);
        historyList = history == null ? new ArrayList<>() : history;
        historyModel.setRowCount(0);
        int restoreRow = -1;
        for (int i = historyList.size() - 1; i >= 0; i--) {
            RideRequest r = historyList.get(i);
            int idx = historyModel.getRowCount();
            historyModel.addRow(new Object[]{
                    r.getRideId(), r.getPassengerName(), r.getPassengerPhone(),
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

    private void updateButtons() {
        boolean hasReq = requestsTable.getSelectedRow() >= 0;
        acceptBtn.setEnabled(hasReq);
        rejectBtn.setEnabled(hasReq);
        RideRequest hist = findHistory(UiHelpers.getSelectedId(historyTable));
        completeBtn.setEnabled(hist != null && hist.getStatus() == RideStatus.ACCEPTED);
    }

    private void updateFeedbackBar() {
        RideRequest target = null;
        RideRequest selected = findHistory(UiHelpers.getSelectedId(historyTable));
        if (selected != null && selected.getStatus() == RideStatus.COMPLETED && selected.getDriverFeedback() == null) {
            target = selected;
        }
        if (target == null) {
            for (int i = historyList.size() - 1; i >= 0; i--) {
                RideRequest r = historyList.get(i);
                if (r.getStatus() == RideStatus.COMPLETED && r.getDriverFeedback() == null) {
                    target = r;
                    break;
                }
            }
        }
        feedbackRide = target;
        if (target == null) {
            feedbackBar.hide();
        } else {
            feedbackBar.showFor("Feedback for ride " + target.getRideId() + " (" + target.getPassengerName() + "):");
        }
    }

    private void decideRequest(RideStatus status) {
        String rideId = UiHelpers.getSelectedId(requestsTable);
        if (rideId == null) {
            return;
        }
        acceptBtn.setEnabled(false);
        rejectBtn.setEnabled(false);
        updateStatus(rideId, status);
    }

    private void markCompleted() {
        String rideId = UiHelpers.getSelectedId(historyTable);
        if (rideId == null) {
            return;
        }
        completeBtn.setEnabled(false);
        updateStatus(rideId, RideStatus.COMPLETED);
    }

    private void updateStatus(String rideId, RideStatus nextStatus) {
        UiHelpers.runAsync(this,
                () -> connector.getRideManagementService().updateRideStatus(rideId, nextStatus),
                updated -> {
                    if (nextStatus == RideStatus.COMPLETED) {
                        UiHelpers.showInfo(this, "Ride Completed",
                                "Ride " + updated.getRideId() + " marked Completed. Submit feedback below.");
                    }
                    refreshData(false);
                },
                this::updateButtons);
    }

    private void handleSubmitFeedback() {
        if (feedbackRide == null) {
            return;
        }
        FeedbackType chosen = feedbackBar.getSelectedFeedback();
        String rideId = feedbackRide.getRideId();
        feedbackBar.getSubmitButton().setEnabled(false);
        UiHelpers.runAsync(this,
                () -> connector.getRideManagementService().submitDriverFeedback(rideId, chosen),
                ok -> {
                    UiHelpers.showInfo(this, "Feedback Saved",
                            "Saved " + chosen + " feedback on Server 3 and Server 2.");
                    refreshData(false);
                },
                () -> feedbackBar.getSubmitButton().setEnabled(true));
    }

    private void toggleAvailability() {
        if (currentDriver == null) {
            return;
        }
        boolean next = !currentDriver.isAvailable();
        availabilityBtn.setEnabled(false);
        UiHelpers.runAsync(this,
                () -> connector.getDriverService().updateDriverAvailability(currentDriver.getId(), next),
                ok -> {
                    if (Boolean.TRUE.equals(ok)) {
                        currentDriver.setAvailable(next);
                        updateHeader();
                    }
                },
                () -> availabilityBtn.setEnabled(true));
    }

    private RideRequest findHistory(String rideId) {
        if (rideId == null) {
            return null;
        }
        for (RideRequest r : historyList) {
            if (rideId.equals(r.getRideId())) {
                return r;
            }
        }
        return null;
    }
}
