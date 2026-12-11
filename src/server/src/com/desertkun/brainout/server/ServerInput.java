package com.desertkun.brainout.server;

import com.desertkun.brainout.BrainOutServer;
import com.desertkun.brainout.client.Client;
import com.desertkun.brainout.online.PlayerRights;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Scanner;

public class ServerInput implements Runnable
{
    private static final String CONTROL_FILE = "console-command.txt";

    private Client root;

    public ServerInput()
    {
        root = new Client(-1, BrainOutServer.Controller);
        root.setRights(PlayerRights.admin);
    }


    @Override
    public void run()
    {
        Thread control = new Thread(this::pollControlFile, "console-control");
        control.setDaemon(true);
        control.start();

        InputStream stream = new BufferedInputStream(System.in);
        final Scanner in = new Scanner(stream);

        while (in.hasNext())
        {
            final String input = in.nextLine();

            BrainOutServer.PostRunnable(() ->
            {
                String output = BrainOutServer.Controller.getConsole().execute(root, input);
                System.out.println("> " + output);
            });
        }
    }

    private void pollControlFile()
    {
        Path file = Paths.get(CONTROL_FILE);

        while (true)
        {
            try
            {
                Thread.sleep(1000);

                if (!Files.isRegularFile(file))
                {
                    continue;
                }

                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                Files.delete(file);

                for (String line : lines)
                {
                    final String input = line.replace("\uFEFF", "").trim();

                    if (input.isEmpty())
                    {
                        continue;
                    }

                    BrainOutServer.PostRunnable(() ->
                    {
                        String output = BrainOutServer.Controller.getConsole().execute(root, input);
                        System.out.println("> " + output);
                    });
                }
            }
            catch (Exception ignored)
            {
            }
        }
    }
}
