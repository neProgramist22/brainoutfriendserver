import java.awt.*;
import java.io.*;
import java.net.IDN;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Base64;
import java.util.List;
import javax.swing.*;

public class Launcher
{
    private static final int DEFAULT_PORT = 36555;
    private static final String DEFAULT_HOST = "localhost";

    private final JFrame frame = new JFrame("BrainOut");
    private final JTextField host = new JTextField(DEFAULT_HOST);
    private final JLabel status = new JLabel(" ");
    private final JButton play = new JButton("Играть");
    private final JButton playOffline = new JButton("Играть без обновления");
    private final JButton exit = new JButton("Выход");
    private final Path root = Paths.get("").toAbsolutePath();

    private int clientXmxMb = 2048;
    private int logMaxMb = 5;
    private int logKeep = 3;

    private void show()
    {
        loadSettings();

        JPanel panel = new JPanel(new GridLayout(0, 1, 6, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(22, 28, 22, 28));

        JLabel title = new JLabel("BRAINOUT", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 28f));

        panel.add(title);
        panel.add(new JLabel("Адрес сервера (host или host:port)"));
        panel.add(host);
        panel.add(play);
        panel.add(playOffline);
        panel.add(exit);
        panel.add(status);

        play.addActionListener(e -> start(true));
        playOffline.addActionListener(e -> start(false));
        exit.addActionListener(e -> frame.dispose());

        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(panel);
        frame.getRootPane().setDefaultButton(play);
        frame.setSize(540, 390);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);

        refreshOfflineButton();
    }

    private void refreshOfflineButton()
    {
        playOffline.setEnabled(clientReady());
        playOffline.setToolTipText(clientReady() ? null
            : "Локальный клиент не найден или повреждён");
    }

    private boolean clientReady()
    {
        Path client = root.resolve("client");
        return Files.isRegularFile(client.resolve("brainout-desktop.jar"))
            && Files.isRegularFile(client.resolve("packages/base.zip"))
            && Files.isRegularFile(client.resolve("packages/freeplay.zip"))
            && Files.isRegularFile(client.resolve("packages/mainmenu.zip"));
    }

    private void start(boolean update)
    {
        final Address address;

        try
        {
            address = parseAddress(host.getText());
        }
        catch (Exception ex)
        {
            status.setText("Некорректный адрес сервера");
            JOptionPane.showMessageDialog(frame, ex.getMessage(), "BrainOut",
                JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!update && !clientReady())
        {
            status.setText("Локальный клиент не найден");
            return;
        }

        saveAddress(host.getText().trim());
        setBusy(true);
        status.setText(update ? "Проверка обновлений…" : "Запуск без обновления…");

        new Thread(() ->
        {
            try
            {
                if (update)
                    runUpdater();

                Path account = root.resolve("account.txt");

                if (!Files.isRegularFile(account))
                    throw new IOException("Положите свой account.txt рядом с Play.cmd");

                List<String> login = Files.readAllLines(account, StandardCharsets.UTF_8);

                if (login.size() != 2 || login.get(0).trim().isEmpty() || login.get(1).trim().isEmpty())
                    throw new IOException("Повреждён account.txt");

                String token = Base64.getEncoder().encodeToString(
                    (address.host + ";" + address.tcp + ";" + address.udp + ";" + address.http)
                        .getBytes(StandardCharsets.UTF_8));

                String xmx = "-Xmx" + clientXmxMb + "m";
                ProcessBuilder game = new ProcessBuilder(
                    root.resolve("runtime/bin/javaw.exe").toString(),
                    xmx, "-jar", "brainout-desktop.jar",
                    "--offline", "--unsafe", "--connect", "brainout://" + token);

                game.directory(root.resolve("client").toFile());
                game.environment().put("BRAINOUT_LOGIN", login.get(0).replace("\uFEFF", ""));
                game.environment().put("BRAINOUT_SECRET", login.get(1));

                rotateLogs();
                game.redirectErrorStream(true).redirectOutput(
                    ProcessBuilder.Redirect.appendTo(root.resolve("client/game.log").toFile()));

                game.start();
                SwingUtilities.invokeLater(frame::dispose);
            }
            catch (Exception ex)
            {
                SwingUtilities.invokeLater(() ->
                {
                    status.setText("Не удалось запустить игру");
                    JOptionPane.showMessageDialog(frame, ex.getMessage(), "BrainOut",
                        JOptionPane.ERROR_MESSAGE);
                    setBusy(false);
                });
            }
        }, "game-launcher").start();
    }

    private void runUpdater() throws Exception
    {
        Process update = new ProcessBuilder("powershell.exe", "-NoProfile",
            "-ExecutionPolicy", "Bypass", "-Command",
            "[Console]::OutputEncoding=[Text.UTF8Encoding]::new($false); & './Update-Client.ps1'; exit $LASTEXITCODE")
            .redirectErrorStream(true).start();

        String last = "";

        try (BufferedReader in = new BufferedReader(
            new InputStreamReader(update.getInputStream(), StandardCharsets.UTF_8)))
        {
            String line;

            while ((line = in.readLine()) != null)
            {
                final String message = line;
                last = line;
                SwingUtilities.invokeLater(() -> status.setText(message));
            }
        }

        if (update.waitFor() != 0)
            throw new IOException("Обновление не удалось. " + last);
    }

    private void rotateLogs()
    {
        try
        {
            Path log = root.resolve("client/game.log");

            if (!Files.isRegularFile(log) || Files.size(log) < logMaxMb * 1024L * 1024L)
                return;

            for (int i = logKeep - 1; i >= 1; i--)
            {
                Path from = root.resolve("client/game.log." + i);
                Path to = root.resolve("client/game.log." + (i + 1));

                if (Files.isRegularFile(from))
                    Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
            }

            Files.move(log, root.resolve("client/game.log.1"),
                StandardCopyOption.REPLACE_EXISTING);
        }
        catch (Exception ignored)
        {
        }
    }

    private void setBusy(boolean busy)
    {
        play.setEnabled(!busy);
        exit.setEnabled(!busy);
        host.setEnabled(!busy);
        refreshOfflineButton();

        if (busy)
            playOffline.setEnabled(false);

        frame.setDefaultCloseOperation(busy ? JFrame.DO_NOTHING_ON_CLOSE : JFrame.DISPOSE_ON_CLOSE);
    }

    private Address parseAddress(String raw) throws IOException
    {
        String value = raw == null ? "" : raw.trim();

        if (value.regionMatches(true, 0, "http://", 0, 7))
            value = value.substring(7);
        if (value.regionMatches(true, 0, "https://", 0, 8))
            value = value.substring(8);

        while (value.endsWith("/"))
            value = value.substring(0, value.length() - 1);

        if (value.isEmpty())
            throw new IOException("Введите адрес сервера");
        if (value.indexOf(';') >= 0 || value.indexOf(' ') >= 0 || value.indexOf('\t') >= 0)
            throw new IOException("Адрес не должен содержать пробелы или символ ;");

        String hostPart = value;
        int port = DEFAULT_PORT;
        int firstColon = value.indexOf(':');

        if (firstColon >= 0)
        {
            if (firstColon != value.lastIndexOf(':'))
                throw new IOException("IPv6-адреса пока не поддерживаются. Укажите host:port");

            hostPart = value.substring(0, firstColon);

            try
            {
                port = Integer.parseInt(value.substring(firstColon + 1));
            }
            catch (NumberFormatException ex)
            {
                throw new IOException("Порт должен быть числом");
            }
        }

        if (hostPart.isEmpty())
            throw new IOException("Введите адрес сервера");
        if (!hostPart.matches("[A-Za-z0-9.-]+") && !hostPart.matches("[0-9.]+"))
            throw new IOException("Некорректный адрес сервера");

        if (!hostPart.equals("localhost"))
        {
            try
            {
                hostPart = IDN.toASCII(hostPart);
            }
            catch (Exception ex)
            {
                throw new IOException("Некорректное имя хоста");
            }
        }

        if (port < 1 || port > 65533)
            throw new IOException("Порт должен быть от 1 до 65533");

        return new Address(hostPart, port, port + 1, port + 2);
    }

    private void loadSettings()
    {
        Path settings = root.resolve("launcher.properties");

        if (!Files.isRegularFile(settings))
        {
            try
            {
                Files.write(settings, (
                    "# Память клиента и ротация логов\n" +
                    "client.xmx.mb=2048\n" +
                    "log.max.mb=5\n" +
                    "log.keep=3\n").getBytes(StandardCharsets.UTF_8));
            }
            catch (Exception ignored)
            {
            }
        }
        else
        {
            try
            {
                for (String line : Files.readAllLines(settings, StandardCharsets.UTF_8))
                {
                    line = line.trim();

                    if (line.isEmpty() || line.startsWith("#") || !line.contains("="))
                        continue;

                    String key = line.substring(0, line.indexOf('=')).trim();
                    String value = line.substring(line.indexOf('=') + 1).trim();

                    if (key.equals("client.xmx.mb"))
                        clientXmxMb = Math.max(512, Integer.parseInt(value));
                    else if (key.equals("log.max.mb"))
                        logMaxMb = Math.max(1, Integer.parseInt(value));
                    else if (key.equals("log.keep"))
                        logKeep = Math.max(1, Integer.parseInt(value));
                }
            }
            catch (Exception ignored)
            {
            }
        }

        Path saved = root.resolve("server-address.txt");

        if (Files.isRegularFile(saved))
        {
            try
            {
                String value = Files.readAllLines(saved, StandardCharsets.UTF_8).get(0).trim();

                if (!value.isEmpty())
                    host.setText(value);
            }
            catch (Exception ignored)
            {
            }
        }
    }

    private void saveAddress(String value)
    {
        try
        {
            Files.write(root.resolve("server-address.txt"),
                value.getBytes(StandardCharsets.UTF_8));
        }
        catch (Exception ignored)
        {
        }
    }

    private static final class Address
    {
        final String host;
        final int tcp, udp, http;

        Address(String host, int tcp, int udp, int http)
        {
            this.host = host;
            this.tcp = tcp;
            this.udp = udp;
            this.http = http;
        }
    }

    public static void main(String[] args)
    {
        SwingUtilities.invokeLater(() -> new Launcher().show());
    }
}
