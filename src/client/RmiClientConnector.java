package client;

import common.DriverService;
import common.RideManagementService;
import common.RideOptionService;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import java.awt.Dimension;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.rmi.NotBoundException;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;

/**
 * Performs fresh RMI lookups to Servers 1–3 and decodes driver avatar bytes in memory.
 */
public class RmiClientConnector {
    private String srv1Host = "localhost";
    private int srv1Port = RideOptionService.DEFAULT_PORT;

    private String srv2Host = "localhost";
    private int srv2Port = DriverService.DEFAULT_PORT;

    private String srv3Host = "localhost";
    private int srv3Port = RideManagementService.DEFAULT_PORT;

    public void configure(String srv1Host, int srv1Port,
                          String srv2Host, int srv2Port,
                          String srv3Host, int srv3Port) {
        this.srv1Host = cleanHost(srv1Host);
        this.srv1Port = srv1Port;
        this.srv2Host = cleanHost(srv2Host);
        this.srv2Port = srv2Port;
        this.srv3Host = cleanHost(srv3Host);
        this.srv3Port = srv3Port;
    }

    public RideOptionService getRideOptionService() throws RemoteException {
        return lookup(srv1Host, srv1Port, RideOptionService.SERVICE_NAME, "Server 1", RideOptionService.class);
    }

    public DriverService getDriverService() throws RemoteException {
        return lookup(srv2Host, srv2Port, DriverService.SERVICE_NAME, "Server 2", DriverService.class);
    }

    public RideManagementService getRideManagementService() throws RemoteException {
        return lookup(srv3Host, srv3Port, RideManagementService.SERVICE_NAME, "Server 3", RideManagementService.class);
    }

    private static <T extends Remote> T lookup(String host, int port, String name, String label, Class<T> type)
            throws RemoteException {
        try {
            return type.cast(LocateRegistry.getRegistry(host, port).lookup(name));
        } catch (NotBoundException | RemoteException e) {
            throw new RemoteException("Cannot connect to " + label + " (" + name + ") at "
                    + host + ":" + port + " — " + e.getMessage(), e);
        }
    }

    /**
     * Decodes raw image bytes directly in memory (zero files written to client disk).
     */
    public static ImageIcon decodeAvatar(byte[] imageBytes, int size) {
        if (imageBytes == null || imageBytes.length == 0) {
            return null;
        }
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(imageBytes));
            if (img == null) {
                return null;
            }
            return new ImageIcon(img.getScaledInstance(size, size, Image.SCALE_SMOOTH));
        } catch (IOException e) {
            return null;
        }
    }

    public static void applyAvatar(JLabel label, byte[] imageBytes, int size) {
        label.setPreferredSize(new Dimension(size + 4, size + 4));
        label.setHorizontalAlignment(SwingConstants.CENTER);
        ImageIcon icon = decodeAvatar(imageBytes, size);
        if (icon != null) {
            label.setIcon(icon);
            label.setText("");
        } else {
            label.setIcon(null);
            label.setText("No photo");
        }
    }

    private static String cleanHost(String host) {
        return (host == null || host.isBlank()) ? "localhost" : host.trim();
    }
}
