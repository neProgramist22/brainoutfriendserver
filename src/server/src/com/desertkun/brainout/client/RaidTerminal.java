package com.desertkun.brainout.client;

import com.badlogic.gdx.utils.Array;
import com.desertkun.brainout.BrainOutServer;
import com.desertkun.brainout.components.PlayerOwnerComponent;
import com.desertkun.brainout.content.OwnableContent;
import com.desertkun.brainout.content.gamecase.Case;
import com.desertkun.brainout.content.instrument.InstrumentSkin;
import com.desertkun.brainout.content.shop.PlayerSkinSlotItem;
import com.desertkun.brainout.data.active.*;
import com.desertkun.brainout.data.consumable.*;
import com.desertkun.brainout.mode.ServerFreeRealization;
import com.desertkun.brainout.online.ClientProfile;
import com.desertkun.brainout.utils.RaidPrices;
import java.math.BigInteger;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.UUID;
import org.json.*;

final class RaidTerminal {
    private static final SecureRandom rng = new SecureRandom();
    private static final BigInteger fee = BigInteger.valueOf(500);
    private static final BigInteger randomCaseFee = BigInteger.valueOf(20);
    private final PlayerClient client;
    private String ticket = "";
    RaidTerminal(PlayerClient client) {this.client=client;}

    private Array<Case> applicableCases(ClientProfile profile) {
        Array<Case> all = BrainOutServer.ContentMgr.queryContent(Case.class,
            c -> !"case-secret".equals(c.getID()) && !"case-5year".equals(c.getID()));
        Array<Case> pool = new Array<>();
        for (Case candidate : all) {
            if (candidate.applicable(profile)) pool.add(candidate);
        }
        return pool;
    }

    void handle(JSONObject args,int id,PlayerHandlers.ClientRequest request) {
        PlayerData p=client.getPlayerData();
        boolean casino=args.optBoolean("casino");
        String object=casino?"friends-casino":"friends-sale";
        if(p==null || !p.isAlive() || p.getMap()==null || !p.getMap().isSafeMap() ||
           p.getMap().getClosestActive(100,p.getX(),p.getY(),ActiveData.class,a->object.equals(a.getCreator().getID()))==null) {
            request.error(id,"Подойдите к терминалу.");return;
        }
        PlayerOwnerComponent owner=p.getComponent(PlayerOwnerComponent.class);
        ClientProfile profile=client.getProfile();
        if(owner==null || profile==null){request.error(id,"Нет инвентаря.");return;}
        ConsumableContainer inv=owner.getConsumableContainer();
        JSONObject wallet=client.getProfile().economy;
        BigDecimal rub;
        BigInteger tokens;
        try {
            rub=new BigDecimal(wallet.optString("rub",String.valueOf(client.getProfile().getInt("ru",0))));
            tokens=new BigInteger(wallet.optString("tokens","0"));
        } catch (NumberFormatException e) {
            request.error(id,"Баланс повреждён, обратитесь к хосту.");return;
        }
        String op=args.optString("op","list");
        JSONObject result=new JSONObject();
        if(!op.equals("list")) {
            if(ticket.isEmpty() || !ticket.equals(args.optString("ticket"))) {request.error(id,"Обновите список.");return;}
            // Consume the ticket only after validation, before the first mutation.
            if (!casino && (op.equals("checkout") || op.equals("sell") || op.equals("all"))) {
                JSONArray items = args.optJSONArray("items");
                if (op.equals("sell")) items = new JSONArray().put(args);
                if (op.equals("all")) {
                    items = new JSONArray();
                    for (ConsumableRecord record : inv.getData().values())
                        items.put(new JSONObject().put("record", record.getId())
                            .put("content", record.getItem().getContent().getID()).put("amount", record.getAmount()));
                }
                if (items == null || items.length() == 0 || items.length() > inv.getData().size) {
                    request.error(id, "Проверьте состав продажи."); return;
                }
                java.util.LinkedHashMap<ConsumableRecord, Integer> sale = new java.util.LinkedHashMap<>();
                for (int i = 0; i < items.length(); i++) {
                    JSONObject line = items.optJSONObject(i);
                    ConsumableRecord record = line == null ? null : inv.get(line.optInt("record", -1));
                    if (record == null || !record.getItem().getContent().getID().equals(line.optString("content"))
                            || sale.containsKey(record)) {
                        request.error(id, "Состав инвентаря изменился."); return;
                    }
                    int count = line.optInt("amount", 0);
                    if (count < 1 || count > record.getAmount()) {
                        request.error(id, "Количество изменилось."); return;
                    }
                    sale.put(record, count);
                    rub = rub.add(RaidPrices.sale(client.getPlayerData(), record, count));
                }
                ticket = "";
                for (java.util.Map.Entry<ConsumableRecord, Integer> line : sale.entrySet()) {
                    ConsumableRecord record = line.getKey();
                    if("instrument-ext-st".equals(record.getItem().getContent().getID()))client.skills.add(24,line.getValue());
                    if (line.getValue() == record.getAmount()) owner.removeConsumable(record);
                    else inv.decConsumable(record, line.getValue());
                }
                ((ServerFreeRealization)BrainOutServer.Controller.getGameMode().getRealization()).snapshotFriendsInventory(client,inv);
                owner.setHookedInstrument(owner.getOptimalHookedInstrument());
                com.desertkun.brainout.components.PlayerRemoteComponent remote =
                    p.getComponent(com.desertkun.brainout.components.PlayerRemoteComponent.class);
                if (remote != null) {
                    remote.setCurrentInstrument(owner.getCurrentInstrument());
                    remote.setHookedInstrument(owner.getHookedInstrument());
                }
                com.desertkun.brainout.data.components.ServerPlayerControllerComponentData controller =
                    p.getComponentWithSubclass(com.desertkun.brainout.data.components.ServerPlayerControllerComponentData.class);
                if (controller != null) controller.updateAttachments();
                owner.updated(p);
                client.sendConsumable();
                if (owner.getCurrentInstrumentRecord() != null)
                    client.sendTCP(new com.desertkun.brainout.common.msg.server.ServerSelectInstrumentMsg(owner.getCurrentInstrumentRecord()));
                BrainOutServer.Controller.getClients().sendTCP(new com.desertkun.brainout.common.msg.server.RemoteUpdateInstrumentMsg(p,owner.getCurrentInstrument(),owner.getHookedInstrument()));
            } else if (casino && (op.equals("spin") || op.equals("spin10"))) {
                int spins = op.equals("spin10") ? 10 : 1;
                BigDecimal cost = new BigDecimal(fee.multiply(BigInteger.valueOf(spins)));
                if (rub.compareTo(cost)<0) {
                    request.error(id,"Недостаточно средств."); return;
                }
                ticket = "";
                JSONArray outcomes = new JSONArray();
                Array<Case> pool = null;
                int earned = 0;
                for (int i=0; i<spins; i++) {
                    int reels = rng.nextInt(8);
                    JSONObject outcome = new JSONObject().put("reels",reels);
                    int matches = Integer.bitCount(reels);
                    if (matches == 3) {
                        if (pool == null) pool = applicableCases(profile);
                        Case prize = pool.size > 0 ? pool.get(rng.nextInt(pool.size))
                            : BrainOutServer.ContentMgr.get("case-standard", Case.class);
                        if (prize != null) {
                            profile.addItem(prize.getID(), 1);
                            client.skills.add(17,1);
                            outcome.put("prize",prize.getID());
                        }
                    } else if (matches == 1) earned += 2;
                    else if (matches == 2) earned += 4;
                    outcomes.put(outcome);
                }
                client.skills.add(16,spins);
                rub=rub.subtract(cost);
                tokens=tokens.add(BigInteger.valueOf(earned));
                if (spins == 1) result = outcomes.getJSONObject(0);
                else result.put("outcomes",outcomes).put("earned",earned);
            } else if (casino && op.equals("case")) {
                BigInteger cost = randomCaseFee;
                if (tokens.compareTo(cost)<0) {
                    request.error(id,"Недостаточно жетонов."); return;
                }
                Array<Case> pool = applicableCases(profile);
                if (pool.size == 0) {
                    request.error(id,"Нет доступных контейнеров."); return;
                }
                ticket = "";
                Case prize = pool.get(rng.nextInt(pool.size));
                tokens=tokens.subtract(cost);
                profile.addItem(prize.getID(), 1);
                result.put("prize",prize.getID());
            } else if (casino && op.equals("case10")) {
                BigInteger cost = randomCaseFee.multiply(BigInteger.TEN);
                if (tokens.compareTo(cost)<0) {
                    request.error(id,"Недостаточно жетонов."); return;
                }
                Array<Case> pool = applicableCases(profile);
                if (pool.size == 0) {
                    request.error(id,"Нет доступных контейнеров."); return;
                }
                ticket = "";
                JSONArray outcomes = new JSONArray();
                for (int i=0; i<10; i++) {
                    Case prize = pool.get(rng.nextInt(pool.size));
                    profile.addItem(prize.getID(), 1);
                    outcomes.put(new JSONObject().put("prize", prize.getID()));
                }
                tokens=tokens.subtract(cost);
                result.put("outcomes", outcomes);
            } else if (casino && op.equals("choose_case")) {
                String caseId = args.optString("case","");
                Case prize = BrainOutServer.ContentMgr.get(caseId, Case.class);
                if (prize == null || "case-secret".equals(caseId) || "case-5year".equals(caseId) || !prize.applicable(profile)) {
                    request.error(id,"Недоступный контейнер."); return;
                }
                BigInteger cost = BigInteger.valueOf(100);
                if (tokens.compareTo(cost)<0) {
                    request.error(id,"Недостаточно жетонов."); return;
                }
                ticket = "";
                tokens=tokens.subtract(cost);
                profile.addItem(prize.getID(), 1);
                result.put("prize",prize.getID());
            } else {request.error(id,"Недоступное действие.");return;}
            wallet.put("rub",RaidPrices.display(rub)).put("tokens",tokens.toString());
            client.store(); client.sendUserProfile();
        }
        JSONArray rows=new JSONArray();
        if(!casino) for(ConsumableRecord r:inv.getData().values()) {
            rows.put(new JSONObject().put("id",r.getId()).put("content",r.getItem().getContent().getID())
                .put("amount",r.getAmount()).put("price",RaidPrices.sale(client.getPlayerData(), r, 1)).put("premium",RaidPrices.premium(r))
                .put("held",owner.getCurrentInstrumentRecord()==r));
        }
        ticket=UUID.randomUUID().toString();
        request.success(id,result.put("ticket",ticket).put("rub",RaidPrices.display(rub)).put("tokens",tokens.toString()).put("rows",rows));
    }
}
