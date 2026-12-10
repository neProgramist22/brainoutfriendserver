import java.awt.*;
import java.io.*;
import java.net.IDN;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Base64;
import javax.swing.*;

public class Launcher {
    private final JFrame frame = new JFrame("BrainOut");
    private final JTextField host = new JTextField("localhost");
    private final JLabel status = new JLabel(" ");
    private final JButton play = new JButton("ИГРАТЬ"), exit = new JButton("ВЫЙТИ");
    private final Path root = Paths.get("").toAbsolutePath();
    private void show() {
        JPanel panel = new JPanel(new GridLayout(0, 1, 6, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(22, 28, 22, 28));
        JLabel title = new JLabel("BRAINOUT", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 28f));
        panel.add(title); panel.add(new JLabel("Адрес сервера")); panel.add(host);
        panel.add(play); panel.add(exit); panel.add(status);
        play.addActionListener(e -> start());
        exit.addActionListener(e -> frame.dispose());
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(panel); frame.getRootPane().setDefaultButton(play);
        frame.setSize(480, 330); frame.setLocationRelativeTo(null); frame.setVisible(true);
    }
    private void start() {
        String address = host.getText().trim();
        if (address.isEmpty() || address.contains(";")) {status.setText("Укажите адрес сервера"); return;}
        play.setEnabled(false); exit.setEnabled(false); host.setEnabled(false);
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        status.setText("Проверка обновлений…");
        new Thread(() -> {
            try {
                Process update = new ProcessBuilder("powershell.exe","-NoProfile","-ExecutionPolicy","Bypass","-Command",
                    "[Console]::OutputEncoding=[Text.UTF8Encoding]::new($false); & './Update-Client.ps1'; exit $LASTEXITCODE")
                    .redirectErrorStream(true).start();
                String last = "";
                try (BufferedReader in = new BufferedReader(new InputStreamReader(update.getInputStream(),StandardCharsets.UTF_8))) {
                    String line;
                    while ((line=in.readLine())!=null) {
                        final String message=line;
                        last=line; SwingUtilities.invokeLater(() -> status.setText(message));
                    }
                }
                if (update.waitFor()!=0) throw new IOException("Обновление не удалось. "+last);
                Path account=root.resolve("account.txt");
                if (!Files.isRegularFile(account)) throw new IOException("Положите свой account.txt рядом с Play.cmd");
                java.util.List<String> login=Files.readAllLines(account,StandardCharsets.UTF_8);
                if (login.size()!=2 || login.get(0).trim().isEmpty() || login.get(1).trim().isEmpty()) throw new IOException("Проверьте account.txt");
                String token=Base64.getEncoder().encodeToString((address+";36555;36556;36557").getBytes(StandardCharsets.UTF_8));
                ProcessBuilder game=new ProcessBuilder(root.resolve("runtime/bin/javaw.exe").toString(),"-Xmx2g","-jar","brainout-desktop.jar","--offline","--unsafe","--connect","brainout://"+token);
                game.directory(root.resolve("client").toFile());
                game.environment().put("BRAINOUT_LOGIN",login.get(0).replace("\uFEFF",""));
                game.environment().put("BRAINOUT_SECRET",login.get(1));
                game.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(root.resolve("client/game.log").toFile()));
                game.start();
                SwingUtilities.invokeLater(frame::dispose);
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    status.setText("Ошибка запуска");
                    JOptionPane.showMessageDialog(frame,ex.getMessage(),"BrainOut",JOptionPane.ERROR_MESSAGE);
                    play.setEnabled(true); exit.setEnabled(true); host.setEnabled(true);
                    frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                });
            }
        },"game-launcher").start();
    }
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new Launcher().show()); }
}
