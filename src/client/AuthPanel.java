package client;

import common.Driver;
import common.Passenger;
import common.RideType;
import common.UserSession;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * Login, Passenger Registration (Server 3), and Driver Registration (Server 2).
 */
public final class AuthPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final String CARD_LOGIN = "LOGIN";
    private static final String CARD_PASSENGER_REG = "PASSENGER_REG";
    private static final String CARD_DRIVER_REG = "DRIVER_REG";
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;

    private final transient RmiClientConnector connector;
    private final transient Consumer<UserSession> onLoginSuccess;

    private final CardLayout cards = new CardLayout();
    private final JPanel cardContainer = new JPanel(cards);
    private final JLabel statusLabel = new JLabel(" ");
    private final JScrollPane passengerScroll;
    private final JScrollPane driverScroll;

    // Login
    private final JTextField loginIdField = new JTextField(22);
    private final JPasswordField loginPassField = new JPasswordField(22);
    private final JButton loginBtn = new JButton("Login");

    // Passenger registration
    private final JTextField pFirst = new JTextField(20);
    private final JTextField pFamily = new JTextField(20);
    private final JTextField pPhone = new JTextField(20);
    private final JTextField pEmail = new JTextField(20);
    private final JPasswordField pPass = new JPasswordField(20);
    private final JPasswordField pConfirm = new JPasswordField(20);
    private final JComboBox<String> pWilaya = new JComboBox<>(ValidationUtils.WILAYAS);
    private final JButton pRegBtn = new JButton("Register Passenger");

    // Driver registration
    private final JTextField dFirst = new JTextField(20);
    private final JTextField dFamily = new JTextField(20);
    private final JTextField dPhone = new JTextField(20);
    private final JTextField dEmail = new JTextField(20);
    private final JPasswordField dPass = new JPasswordField(20);
    private final JPasswordField dConfirm = new JPasswordField(20);
    private final JComboBox<String> dWilaya = new JComboBox<>(ValidationUtils.WILAYAS);
    private final JTextField dVehicle = new JTextField(20);
    private final JComboBox<RideType> dRideType = new JComboBox<>(RideType.values());
    private final JTextField dMaxPax = new JTextField("4", 20);
    private final JTextField dEta = new JTextField("10", 20);
    private final JComboBox<String> dAvailability = new JComboBox<>(new String[]{"Available Now", "Scheduled Only"});
    private final JLabel dPhotoPreview = new JLabel("No photo");
    private final JLabel dPhotoName = new JLabel("Select a .jpg or .png file (max 5 MB)");
    private byte[] driverPhotoBytes;
    private String driverPhotoName;
    private final JButton dRegBtn = new JButton("Register Driver");

    public AuthPanel(RmiClientConnector connector, Consumer<UserSession> onLoginSuccess) {
        this.connector = connector;
        this.onLoginSuccess = onLoginSuccess;

        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        pWilaya.setSelectedIndex(15); // 16 - Algiers
        dWilaya.setSelectedIndex(15);

        JPanel header = new JPanel(new BorderLayout(4, 4));
        header.add(new JLabel("Distributed Ride Booking System (Java RMI)"), BorderLayout.NORTH);
        header.add(statusLabel, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        passengerScroll = new JScrollPane(wrapCentered(buildPassengerForm()));
        driverScroll = new JScrollPane(wrapCentered(buildDriverForm()));
        cardContainer.add(wrapCentered(buildLoginForm()), CARD_LOGIN);
        cardContainer.add(passengerScroll, CARD_PASSENGER_REG);
        cardContainer.add(driverScroll, CARD_DRIVER_REG);
        add(cardContainer, BorderLayout.CENTER);
        showCard(CARD_LOGIN);
    }

    public void resetForLogout() {
        loginPassField.setText("");
        statusLabel.setText("Signed out.");
        showCard(CARD_LOGIN);
    }

    private JPanel buildLoginForm() {
        JPanel panel = UiHelpers.createTitledPanel("Sign In (Passenger or Driver)");
        JPanel form = UiHelpers.createFormPanel();
        UiHelpers.addFormRow(form, 0, "Phone or Email:", loginIdField);
        UiHelpers.addFormRow(form, 1, "Password:", loginPassField);
        panel.add(form, BorderLayout.CENTER);

        JButton newDriver = new JButton("New Driver");
        JButton newPassenger = new JButton("New Passenger");
        newDriver.addActionListener(e -> showCard(CARD_DRIVER_REG));
        newPassenger.addActionListener(e -> showCard(CARD_PASSENGER_REG));
        loginBtn.addActionListener(e -> handleLogin());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(newDriver);
        actions.add(newPassenger);
        actions.add(loginBtn);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildPassengerForm() {
        JPanel panel = UiHelpers.createTitledPanel("Passenger Registration (Server 3)");
        JPanel form = UiHelpers.createFormPanel();
        int r = 0;
        UiHelpers.addFormRow(form, r++, "First Name:", pFirst);
        UiHelpers.addFormRow(form, r++, "Family Name:", pFamily);
        UiHelpers.addFormRow(form, r++, "Phone (05/06/07...):", pPhone);
        UiHelpers.addFormRow(form, r++, "Email:", pEmail);
        UiHelpers.addFormRow(form, r++, "Password:", pPass);
        UiHelpers.addFormRow(form, r++, "Confirm Password:", pConfirm);
        UiHelpers.addFormRow(form, r, "Wilaya:", pWilaya);
        panel.add(form, BorderLayout.CENTER);

        JButton back = new JButton("Back to Login");
        back.addActionListener(e -> showCard(CARD_LOGIN));
        pRegBtn.addActionListener(e -> handlePassengerRegister());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(back);
        actions.add(pRegBtn);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildDriverForm() {
        JPanel panel = UiHelpers.createTitledPanel("Driver Registration (Server 2)");
        JPanel form = UiHelpers.createFormPanel();
        int r = 0;
        UiHelpers.addFormRow(form, r++, "First Name:", dFirst);
        UiHelpers.addFormRow(form, r++, "Family Name:", dFamily);
        UiHelpers.addFormRow(form, r++, "Phone (05/06/07...):", dPhone);
        UiHelpers.addFormRow(form, r++, "Email:", dEmail);
        UiHelpers.addFormRow(form, r++, "Password:", dPass);
        UiHelpers.addFormRow(form, r++, "Confirm Password:", dConfirm);
        UiHelpers.addFormRow(form, r++, "Wilaya:", dWilaya);
        UiHelpers.addFormRow(form, r++, "Vehicle Type:", dVehicle);
        UiHelpers.addFormRow(form, r++, "Ride Tier:", dRideType);
        UiHelpers.addFormRow(form, r++, "Max Passengers:", dMaxPax);
        UiHelpers.addFormRow(form, r++, "Est. Arrival (min):", dEta);
        UiHelpers.addFormRow(form, r++, "Availability:", dAvailability);

        JButton chooseBtn = new JButton("Choose Photo...");
        chooseBtn.addActionListener(e -> chooseDriverPhoto());
        JPanel photoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        dPhotoPreview.setBorder(BorderFactory.createEtchedBorder());
        photoRow.add(dPhotoPreview);
        photoRow.add(chooseBtn);
        photoRow.add(dPhotoName);
        UiHelpers.addFormRow(form, r, "Profile Picture:", photoRow);
        panel.add(form, BorderLayout.CENTER);

        JButton back = new JButton("Back to Login");
        back.addActionListener(e -> showCard(CARD_LOGIN));
        dRegBtn.addActionListener(e -> handleDriverRegister());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(back);
        actions.add(dRegBtn);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    private void handleLogin() {
        String id;
        String password;
        try {
            id = ValidationUtils.requireValidLoginIdentifier(loginIdField.getText());
            password = ValidationUtils.requireNonEmpty(new String(loginPassField.getPassword()), "Password");
        } catch (IllegalArgumentException ex) {
            statusLabel.setText(ex.getMessage());
            UiHelpers.showError(this, ex.getMessage());
            return;
        }

        loginBtn.setEnabled(false);
        statusLabel.setText("Authenticating...");
        UiHelpers.runAsync(this,
                () -> connector.getRideManagementService().login(id, password),
                session -> {
                    if (session == null) {
                        statusLabel.setText("Invalid phone/email or password.");
                        UiHelpers.showError(this, "Invalid phone/email or password.");
                        return;
                    }
                    loginPassField.setText("");
                    statusLabel.setText(" ");
                    onLoginSuccess.accept(session);
                },
                () -> loginBtn.setEnabled(true));
    }

    private void handlePassengerRegister() {
        Passenger p = new Passenger();
        try {
            p.setFirstName(ValidationUtils.requireNonEmpty(pFirst.getText(), "First name"));
            p.setFamilyName(ValidationUtils.requireNonEmpty(pFamily.getText(), "Family name"));
            p.setPhoneNumber(ValidationUtils.requireValidAlgerianPhone(pPhone.getText()));
            p.setEmail(ValidationUtils.requireValidEmail(pEmail.getText()));
            p.setPassword(ValidationUtils.requireMatchingPasswords(pPass.getPassword(), pConfirm.getPassword()));
            p.setWilaya(String.valueOf(pWilaya.getSelectedItem()));
        } catch (IllegalArgumentException ex) {
            UiHelpers.showError(this, ex.getMessage());
            return;
        }

        pRegBtn.setEnabled(false);
        statusLabel.setText("Registering passenger on Server 3...");
        UiHelpers.runAsync(this,
                () -> connector.getRideManagementService().registerPassenger(p),
                saved -> {
                    pFirst.setText("");
                    pFamily.setText("");
                    pPhone.setText("");
                    pEmail.setText("");
                    pPass.setText("");
                    pConfirm.setText("");
                    loginIdField.setText(saved.getEmail());
                    statusLabel.setText("Passenger registered (" + saved.getId() + ").");
                    UiHelpers.showInfo(this, "Registration Successful",
                            "Created passenger " + saved.getFullName() + " (" + saved.getId() + ").");
                    showCard(CARD_LOGIN);
                },
                () -> pRegBtn.setEnabled(true));
    }

    private void handleDriverRegister() {
        Driver d = new Driver();
        try {
            d.setFirstName(ValidationUtils.requireNonEmpty(dFirst.getText(), "First name"));
            d.setFamilyName(ValidationUtils.requireNonEmpty(dFamily.getText(), "Family name"));
            d.setPhoneNumber(ValidationUtils.requireValidAlgerianPhone(dPhone.getText()));
            d.setEmail(ValidationUtils.requireValidEmail(dEmail.getText()));
            d.setPassword(ValidationUtils.requireMatchingPasswords(dPass.getPassword(), dConfirm.getPassword()));
            d.setWilaya(String.valueOf(dWilaya.getSelectedItem()));
            d.setVehicleType(ValidationUtils.requireNonEmpty(dVehicle.getText(), "Vehicle type"));
            d.setRideType((RideType) dRideType.getSelectedItem());
            d.setMaxPassengers(ValidationUtils.parsePositiveInt(dMaxPax.getText(), "Max passengers"));
            d.setEstimatedArrivalMinutes(ValidationUtils.parsePositiveInt(dEta.getText(), "Estimated arrival time"));
            d.setAvailable(dAvailability.getSelectedIndex() == 0);
            if (driverPhotoBytes == null || driverPhotoBytes.length == 0) {
                throw new IllegalArgumentException("Please select a driver profile picture (.jpg or .png).");
            }
            d.setProfilePictureName(driverPhotoName);
            d.setProfilePicture(driverPhotoBytes);
        } catch (IllegalArgumentException ex) {
            UiHelpers.showError(this, ex.getMessage());
            return;
        }

        dRegBtn.setEnabled(false);
        statusLabel.setText("Registering driver on Server 2...");
        UiHelpers.runAsync(this,
                () -> connector.getDriverService().registerDriver(d),
                saved -> {
                    dFirst.setText("");
                    dFamily.setText("");
                    dPhone.setText("");
                    dEmail.setText("");
                    dPass.setText("");
                    dConfirm.setText("");
                    dVehicle.setText("");
                    dMaxPax.setText("4");
                    dEta.setText("10");
                    driverPhotoBytes = null;
                    driverPhotoName = null;
                    dPhotoPreview.setIcon(null);
                    dPhotoPreview.setText("No photo");
                    dPhotoName.setText("Select a .jpg or .png file (max 5 MB)");
                    loginIdField.setText(saved.getEmail());
                    statusLabel.setText("Driver registered (" + saved.getId() + ").");
                    UiHelpers.showInfo(this, "Registration Successful",
                            "Created driver " + saved.getFullName() + " (" + saved.getId() + ").");
                    showCard(CARD_LOGIN);
                },
                () -> dRegBtn.setEnabled(true));
    }

    private void chooseDriverPhoto() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Images (*.jpg, *.jpeg, *.png)", "jpg", "jpeg", "png"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            if (bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
                throw new IllegalArgumentException("Image file must be non-empty and under 5 MB.");
            }
            if (ImageIO.read(new ByteArrayInputStream(bytes)) == null) {
                throw new IllegalArgumentException("Selected file is not a valid image.");
            }
            driverPhotoBytes = bytes;
            driverPhotoName = file.getName();
            RmiClientConnector.applyAvatar(dPhotoPreview, bytes, 48);
            dPhotoName.setText(file.getName() + " (" + (bytes.length / 1024 + 1) + " KB)");
        } catch (IOException | IllegalArgumentException ex) {
            UiHelpers.showError(this, ex.getMessage());
        }
    }

    private void showCard(String name) {
        cards.show(cardContainer, name);
        if (CARD_PASSENGER_REG.equals(name)) {
            SwingUtilities.invokeLater(() -> passengerScroll.getVerticalScrollBar().setValue(0));
        } else if (CARD_DRIVER_REG.equals(name)) {
            SwingUtilities.invokeLater(() -> driverScroll.getVerticalScrollBar().setValue(0));
        }
    }

    private static JPanel wrapCentered(JPanel panel) {
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.add(panel);
        return wrapper;
    }
}
