package org.mage.test.game;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import mage.MageObject;
import mage.constants.PhaseStep;
import mage.constants.Zone;
import mage.game.Game;
import mage.players.PlayableObjectStats;
import mage.players.PlayableObjectsList;
import mage.players.Player;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.serverside.base.CardTestPlayerBase;

import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The mana cost a spell will be charged, told before it is cast: each playable record of a spell
 * carries {@code cost}, the cost {@code PlayerImpl.canPlay} computed after every cost modification
 * on the table, which the web door sends as
 * {@code canPlayObjects.objects[cardId].basicCastAbilities[i].cost}. « Et la réduction de coût la
 * dedans ? » (the owner, 29 November): Metalwork Colossus was shown {11} with 17 mana value of
 * noncreature artifacts out. Each test also casts the spell, to see that the cost told is the one
 * charged.
 *
 * @author ClaudeMTG
 */
public class PlayableCostTest extends CardTestPlayerBase {

    /** The costs told for the playable records of the object named {@code name}, joined by "|". */
    public static String playableCost(Game game, Player player, String name) {
        PlayableObjectsList playable = player.getPlayableObjects(game, Zone.ALL);
        TreeSet<String> costs = new TreeSet<>();
        boolean found = false;
        for (Map.Entry<UUID, PlayableObjectStats> e : playable.getObjects().entrySet()) {
            MageObject object = game.getObject(e.getKey());
            if (object == null || !object.getName().equals(name)) {
                continue;
            }
            found = true;
            for (UUID abilityId : e.getValue().getPlayableAbilityIds()) {
                String cost = e.getValue().getCost(abilityId);
                if (cost != null) {
                    costs.add(cost);
                }
            }
        }
        Assert.assertTrue(name + " is not playable", found);
        return String.join("|", costs);
    }

    @Test
    public void test_MetalworkColossus_FullyReduced() {
        // Metalwork Colossus {11}: costs {X} less, X the total mana value of noncreature artifacts you control
        addCard(Zone.HAND, playerA, "Metalwork Colossus", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Darksteel Ingot", 4); // 4 x 3 = 12

        runCode("before the cast", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Assert.assertEquals("{0}", playableCost(game, player, "Metalwork Colossus"));

            // what the web door sends (Frames.GSON serializes the GameView by reflection, field names kept)
            PlayableObjectsList playable = player.getPlayableObjects(game, Zone.ALL);
            UUID colossusId = player.getHand().getCards(game).stream()
                    .filter(c -> c.getName().equals("Metalwork Colossus")).findFirst().get().getId();
            JsonObject json = new Gson().toJsonTree(playable).getAsJsonObject();
            JsonObject record = json.getAsJsonObject("objects").getAsJsonObject(colossusId.toString())
                    .getAsJsonArray("basicCastAbilities").get(0).getAsJsonObject();
            Assert.assertEquals("{0}", record.get("cost").getAsString());
            // the record's id is the real card's spell ability (getPlayable runs on a simulated game)
            Assert.assertEquals(game.getCard(colossusId).getSpellAbility().getId().toString(),
                    record.get("id").getAsString());
        });
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Metalwork Colossus");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();
        assertPermanentCount(playerA, "Metalwork Colossus", 1);
        assertTappedCount("Darksteel Ingot", false, 4);
    }

    @Test
    public void test_MetalworkColossus_PartlyReduced() {
        addCard(Zone.HAND, playerA, "Metalwork Colossus", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Darksteel Ingot", 1); // 3
        addCard(Zone.BATTLEFIELD, playerA, "Island", 8);

        runCode("before the cast", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Assert.assertEquals("{8}", playableCost(game, player, "Metalwork Colossus"));
        });
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Metalwork Colossus");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();
        assertPermanentCount(playerA, "Metalwork Colossus", 1);
        assertTappedCount("Island", true, 8);
        assertTappedCount("Darksteel Ingot", false, 1);
    }

    @Test
    public void test_UginTheIneffable_ColorlessSpellCostsTwoLess() {
        // Ugin, the Ineffable: colorless spells you cast cost {2} less
        addCard(Zone.BATTLEFIELD, playerA, "Ugin, the Ineffable", 1);
        // Juggernaut {4}
        addCard(Zone.HAND, playerA, "Juggernaut", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Island", 2);

        runCode("before the cast", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Assert.assertEquals("{2}", playableCost(game, player, "Juggernaut"));
        });
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Juggernaut");

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();
        assertPermanentCount(playerA, "Juggernaut", 1);
        assertTappedCount("Island", true, 2);
    }

    @Test
    public void test_Thalia_NoncreatureSpellCostsOneMore() {
        // Thalia, Guardian of Thraben: noncreature spells cost {1} more
        addCard(Zone.BATTLEFIELD, playerB, "Thalia, Guardian of Thraben", 1);
        addCard(Zone.HAND, playerA, "Lightning Bolt", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 2);

        runCode("before the cast", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Assert.assertEquals("{1}{R}", playableCost(game, player, "Lightning Bolt"));
        });
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();
        assertLife(playerB, 20 - 3);
        assertTappedCount("Mountain", true, 2);
    }

    @Test
    public void test_XStaysX() {
        // Fireball {X}{R}: X is not announced before the cast
        addCard(Zone.HAND, playerA, "Fireball", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 3);

        runCode("before the cast", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Assert.assertEquals("{X}{R}", playableCost(game, player, "Fireball"));
        });

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();
    }
}
