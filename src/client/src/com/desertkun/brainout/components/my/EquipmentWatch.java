package com.desertkun.brainout.components.my;

import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.client.states.CSGame;
import com.desertkun.brainout.components.PlayerOwnerComponent;
import com.desertkun.brainout.content.consumable.ConsumableContent;
import com.desertkun.brainout.content.consumable.impl.InstrumentConsumableItem;
import com.desertkun.brainout.data.ClientMap;
import com.desertkun.brainout.data.active.PlayerData;
import com.desertkun.brainout.data.components.PlayerComponentData;
import com.desertkun.brainout.data.consumable.ConsumableRecord;
import com.desertkun.brainout.gs.ActionPhaseState;
import com.desertkun.brainout.menu.impl.ActionPhaseMenu;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Comparator;

/** Per local spawn. Never grant items or activate consumables during recovery. */
public final class EquipmentWatch
{
    private float nextCheck, heartbeat, missing, cooldown;
    private ConsumableRecord last;
    private boolean started;
    private float syncDelay = 0.75f;
    private int sequence;

    private static boolean selectable(ConsumableRecord record)
    {
        if (record == null || !(record.getItem() instanceof InstrumentConsumableItem)) return false;
        InstrumentConsumableItem item = (InstrumentConsumableItem)record.getItem();
        return item.getInstrumentData() != null &&
            item.getContent().getSelectKind() == ConsumableContent.SelectKind.selectable;
    }

    void update(MyPlayerComponent controls, PlayerData player, float dt)
    {
        syncDelay -= dt;
        nextCheck -= dt;
        heartbeat -= dt;
        cooldown -= dt;
        if (nextCheck > 0) return;
        nextCheck = 0.25f;
        if (player == null || !(BrainOutClient.ClientController.getGameMode() instanceof com.desertkun.brainout.mode.GameModeFree)) return;
        CSGame game = BrainOutClient.ClientController.getState(CSGame.class);
        if (game == null || game.getPlayerData() != player || !player.isAlive()) return;
        if (!(BrainOutClient.getInstance().topState() instanceof ActionPhaseState)) return;
        ActionPhaseState state = (ActionPhaseState)BrainOutClient.getInstance().topState();
        PlayerOwnerComponent owner = player.getComponent(PlayerOwnerComponent.class);
        if (heartbeat <= 0)
        {
            log(started ? "snapshot" : "spawn", player, owner, state);
            started = true;
            heartbeat = 15;
        }
        if (owner == null || !owner.isEnabled() || player.isWounded())
        {
            missing = 0;
            return;
        }
        ConsumableRecord current = owner.getCurrentInstrumentRecord();
        boolean valid = current != null && owner.getConsumableContainer().get(current.getId()) == current &&
            owner.getCurrentInstrument() != null && owner.getCurrentInstrument() == player.getCurrentInstrument();
        if (valid)
        {
            if (selectable(current)) last = current;
            missing = 0;
            if (syncDelay > 0) return;
        }
        PlayerComponentData pc = player.getComponent(PlayerComponentData.class);
        if (BrainOutClient.Env.getGameController().getControllerMode() !=
            com.desertkun.brainout.controllers.GameController.ControllerMode.action ||
            state.topMenu() != state.getActionPhaseMenu() || state.topMenu() == null ||
            (pc != null && pc.isPlayingCustomAnimation()) ||
            (player.getCurrentInstrument() != null && player.getCurrentInstrument().isForceSelect()))
        {
            missing = 0;
            return;
        }
        if (!com.desertkun.brainout.BrainOut.OnlineEnabled() && (syncDelay <= 0 || (!valid && missing == 0)))
        {
            syncDelay = 15;
            final int attempt = ++sequence;
            final String dimension = player.getDimension();
            org.json.JSONObject args = new org.json.JSONObject().put("body", player.getId())
                .put("map", dimension).put("record", valid ? current.getId() : -1);
            BrainOutClient.SocialController.sendRequest("friends_equipment", args,
                new com.desertkun.brainout.client.SocialController.RequestCallback()
                {
                    public void success(org.json.JSONObject reply)
                    {
                        if (sequence != attempt || BrainOutClient.ClientController.getState(CSGame.class) != game ||
                            game.getPlayerData() != player || !dimension.equals(player.getDimension()) ||
                            !player.isAlive() || player.isWounded() || !owner.isEnabled() ||
                            owner.getCurrentInstrumentRecord() != current || state.topMenu() != state.getActionPhaseMenu() ||
                            (pc != null && pc.isPlayingCustomAnimation())) return;
                        int id = reply.optInt("record", -1);
                        if (id < 0)
                        {
                            if (valid && selectable(current)) controls.selectRecord(current, null);
                            return;
                        }
                        ConsumableRecord authoritative = owner.getConsumableContainer().get(id);
                        if (!selectable(authoritative) || !reply.optString("content").equals(
                            authoritative.getItem().getContent().getID())) return;
                        if (authoritative == current && valid) return;
                        controls.acceptServerSelection(owner, authoritative);
                        log("server-restored", player, owner, state);
                    }
                    public void error(String reason) { /* Older servers use local recovery. */ }
                });
        }
        if (valid) return;
        missing += 0.25f;
        if (missing < 1 || cooldown > 0) return;
        cooldown = 5;
        ConsumableRecord target = current;
        if (current != null && !selectable(current))
        {
            log("locked", player, owner, state);
            return;
        }
        if (current != null && owner.getConsumableContainer().get(current.getId()) != current)
        {
            target = null;
        }
        if (target == null && last != null && owner.getConsumableContainer().get(last.getId()) == last &&
            selectable(last)) target = last;
        if (target == null)
        {
            com.badlogic.gdx.utils.Array<ConsumableRecord> options = owner.getConsumableContainer().queryRecords(EquipmentWatch::selectable);
            if (options.size == 0)
            {
                log("no-selectable-item", player, owner, state);
                return;
            }
            options.sort(Comparator.comparingInt(InstrumentConsumableItem::SortRecords));
            target = options.first();
        }
        log("missing target=" + target.getId(), player, owner, state);
        controls.selectRecord(target, null);
        log(owner.getCurrentInstrumentRecord() == target && player.getCurrentInstrument() != null
            ? "restored-local" : "deferred", player, owner, state);
    }

    private static void log(String event, PlayerData p, PlayerOwnerComponent owner, ActionPhaseState state)
    {
        try
        {
            ActionPhaseMenu hud = state.getActionPhaseMenu();
            ClientMap map = p.getMap(ClientMap.class);
            String line = Instant.now() + " " + event + " map=" + p.getDimension() +
                " xy=" + p.getX() + "," + p.getY() + " wounded=" + p.isWounded() +
                " enabled=" + (owner != null && owner.isEnabled()) +
                " record=" + (owner == null || owner.getCurrentInstrumentRecord() == null
                    ? -1 : owner.getCurrentInstrumentRecord().getId()) +
                " held=" + (p.getCurrentInstrument() == null ? "none" : p.getCurrentInstrument().getContent().getID()) +
                " mode=" + BrainOutClient.Env.getGameController().getControllerMode() +
                " menu=" + (state.topMenu() == null ? "none" : state.topMenu().getClass().getSimpleName()) +
                " hud=" + (hud == null ? "absent" : hud.diagnosticState(p)) +
                " post=" + (state.getPostEffects().getPostEffect() == null ? "none" :
                    state.getPostEffects().getPostEffect().getClass().getSimpleName()) +
                " " + (map == null ? "no-map" : map.lightDiagnostic()) + System.lineSeparator();
            append(line);
        }
        catch (Exception ignored) { /* Diagnostics must not interrupt gameplay. */ }
    }

    public static void renderEvent(String message)
    {
        append(Instant.now() + " render " + message + System.lineSeparator());
    }

    private static void append(String line)
    {
        try
        {
            Path file = Paths.get("equipment-diagnostics.log");
            if (Files.exists(file) && Files.size(file) >= 1048576)
                Files.move(file, file.resolveSibling("equipment-diagnostics.previous.log"), StandardCopyOption.REPLACE_EXISTING);
            Files.write(file, line.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        catch (Exception ignored) { /* Diagnostics must not interrupt gameplay. */ }
    }
}
