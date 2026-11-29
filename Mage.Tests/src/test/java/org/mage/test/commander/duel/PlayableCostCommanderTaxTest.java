package org.mage.test.commander.duel;

import mage.constants.PhaseStep;
import mage.constants.Zone;
import org.junit.Assert;
import org.junit.Test;
import org.mage.test.game.PlayableCostTest;
import org.mage.test.serverside.base.CardTestCommanderDuelBase;

/**
 * The cost told before a commander is cast carries its tax (903.8), like the cost it is paid for
 * ({@link PaidCostCommanderTaxTest}): {R} before the first cast, {2}{R} before the second.
 *
 * @author ClaudeMTG
 */
public class PlayableCostCommanderTaxTest extends CardTestCommanderDuelBase {

    @Test
    public void test_SecondCastToldWithTheTax() {
        addCard(Zone.COMMAND, playerA, "Lightning Bolt", 1);
        addCard(Zone.BATTLEFIELD, playerA, "Mountain", 4);

        runCode("before the first cast", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Assert.assertEquals("{R}", PlayableCostTest.playableCost(game, player, "Lightning Bolt"));
        });
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        setChoice(playerA, true); // back to the command zone
        waitStackResolved(1, PhaseStep.PRECOMBAT_MAIN);

        runCode("before the second cast", 1, PhaseStep.PRECOMBAT_MAIN, playerA, (info, player, game) -> {
            Assert.assertEquals("{2}{R}", PlayableCostTest.playableCost(game, player, "Lightning Bolt"));
        });
        castSpell(1, PhaseStep.PRECOMBAT_MAIN, playerA, "Lightning Bolt", playerB);
        setChoice(playerA, true);

        setStrictChooseMode(true);
        setStopAt(1, PhaseStep.END_TURN);
        execute();
        assertLife(playerB, 40 - 3 - 3);
        assertTappedCount("Mountain", true, 4);
    }
}
