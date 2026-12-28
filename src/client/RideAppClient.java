package client;

import common.DriverService;
import common.EnvConfig;
import common.RideManagementService;
import common.RideOptionService;
import common.UserRole;
import common.UserSession;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Main Java Swing window using plain default Swing and {@link CardLayout}
 * to switch between Authentication, Passenger, and Driver views.
 * Optional CLI flags: {@code --srv1=host[:port] --srv2=host[:port] --srv3=host[:port]}
 */
public final class RideAppClient extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final String CARD_AUTH = "AUTH";
    private static final String CARD_PASSENGER = "PASSENGER";
    private static final String CARD_DRIVER = "DRIVER";

    private final CardLayout rootLayout = new CardLayout();
    private final JPanel rootPanel = new JPanel(rootLayout);

    private final AuthPanel authPanel;
    private final PassengerPanel passengerPanel;
    private final DriverPanel driverPanel;

    public RideAppClient(RmiClientConnector connector) {
        super("Distributed Ride Booking System");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(980, 700);
        setMinimumSize(new Dimension(820, 580));
        setLocationRelativeTo(null);

        authPanel = new AuthPanel(connector, this::handleLoginSuccess);
        passengerPanel = new PassengerPanel(connector, this::handleLogout, this::shutdown);
        driverPanel = new DriverPanel(connector, this::handleLogout);

        rootPanel.add(authPanel, CARD_AUTH);
        rootPanel.add(passengerPanel, CARD_PASSENGER);
        rootPanel.add(driverPanel, CARD_DRIVER);
        setContentPane(rootPanel);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                shutdown();
            }
        });

        rootLayout.show(rootPanel, CARD_AUTH);
    }

    private void handleLoginSuccess(UserSession session) {
        if (session.getRole() == UserRole.PASSENGER) {
            driverPanel.stopPolling();
            passengerPanel.loadSession(session);
            rootLayout.show(rootPanel, CARD_PASSENGER);
        } else if (session.getRole() == UserRole.DRIVER) {
            passengerPanel.stopPolling();
            driverPanel.loadSession(session);
            rootLayout.show(rootPanel, CARD_DRIVER);
        }
    }

    private void handleLogout() {
        passengerPanel.stopPolling();
        driverPanel.stopPolling();
        authPanel.resetForLogout();
        rootLayout.show(rootPanel, CARD_AUTH);
    }

    private void shutdown() {
        passengerPanel.stopPolling();
        driverPanel.stopPolling();
        dispose();
        System.exit(0);
    }

    public static void main(String[] args) {
        RmiClientConnector connector = new RmiClientConnector();
        parseCliEndpoints(args, connector);
        SwingUtilities.invokeLater(() -> new RideAppClient(connector).setVisible(true));
    }

    private static void parseCliEndpoints(String[] args, RmiClientConnector connector) {
        String h1 = EnvConfig.get("SRV1_HOST", "localhost");
        int p1 = EnvConfig.getInt("SRV1_PORT", RideOptionService.DEFAULT_PORT);
        String h2 = EnvConfig.get("SRV2_HOST", "localhost");
        int p2 = EnvConfig.getInt("SRV2_PORT", DriverService.DEFAULT_PORT);
        String h3 = EnvConfig.get("SRV3_HOST", "localhost");
        int p3 = EnvConfig.getInt("SRV3_PORT", RideManagementService.DEFAULT_PORT);

        for (String arg : args) {
            if (arg.startsWith("--srv1=")) {
                String[] hp = splitHostPort(arg.substring(7), p1);
                h1 = hp[0];
                p1 = Integer.parseInt(hp[1]);
            } else if (arg.startsWith("--srv2=")) {
                String[] hp = splitHostPort(arg.substring(7), p2);
                h2 = hp[0];
                p2 = Integer.parseInt(hp[1]);
            } else if (arg.startsWith("--srv3=")) {
                String[] hp = splitHostPort(arg.substring(7), p3);
                h3 = hp[0];
                p3 = Integer.parseInt(hp[1]);
            }
        }
        connector.configure(h1, p1, h2, p2, h3, p3);
    }

    private static String[] splitHostPort(String spec, int defaultPort) {
        int colon = spec.lastIndexOf(':');
        if (colon > 0 && colon < spec.length() - 1) {
            return new String[]{spec.substring(0, colon), spec.substring(colon + 1)};
        }
        return new String[]{spec, String.valueOf(defaultPort)};
    }
}
