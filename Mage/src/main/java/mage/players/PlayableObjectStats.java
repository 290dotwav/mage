package mage.players;

import mage.abilities.ActivatedAbility;
import mage.abilities.PlayLandAbility;
import mage.abilities.SpellAbility;
import mage.abilities.mana.BasicManaAbility;
import mage.constants.SpellAbilityType;
import mage.util.Copyable;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Contains stats with playable abilities for one object
 *
 * @author JayDi85
 */
public class PlayableObjectStats implements Serializable, Copyable<PlayableObjectStats> {

    // map: ability.id -> ability.rules
    List<PlayableObjectRecord> basicManaAbilities = new ArrayList<>();
    List<PlayableObjectRecord> basicPlayAbilities = new ArrayList<>();
    List<PlayableObjectRecord> basicCastAbilities = new ArrayList<>();
    List<PlayableObjectRecord> other = new ArrayList<>();

    public PlayableObjectStats() {
    }

    public PlayableObjectStats(List<ActivatedAbility> activatedAbilities) {
        load(activatedAbilities);
    }

    public PlayableObjectStats(List<ActivatedAbility> activatedAbilities, Map<UUID, String> costs) {
        load(activatedAbilities, costs);
    }

    public void load(List<ActivatedAbility> activatedAbilities) {
        load(activatedAbilities, null);
    }

    /**
     * @param costs spell ability id -> the mana cost that cast will be charged (null: none told),
     *              see {@link PlayableObjectRecord#getCost()}
     */
    public void load(List<ActivatedAbility> activatedAbilities, Map<UUID, String> costs) {
        this.basicManaAbilities.clear();
        this.basicPlayAbilities.clear();
        this.basicCastAbilities.clear();
        this.other.clear();

        // split abilities to types (it allows to enable or disable playable icon)
        for (ActivatedAbility ability : activatedAbilities) {
            List<PlayableObjectRecord> dest;
            if (ability instanceof BasicManaAbility) {
                dest = this.basicManaAbilities;
            } else if (ability instanceof PlayLandAbility) {
                dest = this.basicPlayAbilities;
            } else if (ability instanceof SpellAbility && (((SpellAbility) ability).getSpellAbilityType() == SpellAbilityType.BASE)) {
                dest = this.basicCastAbilities;
            } else {
                dest = this.other;
            }

            // collect info about abilities, must be simple online text (html symbols are possible)
            // kept whole: a web client offers each record as the way to play it, and an ability no card prints
            // (reconfigure's unattach, turning a face-down permanent face up) has nothing else to complete a cut
            // from; the card icons popup cuts its own lines (PlayableCountIcon)
            String shortInfo = ability.toString();
            shortInfo = shortInfo.replace("<br>", " ");
            shortInfo = shortInfo.replace("\n", " ");
            dest.add(new PlayableObjectRecord(ability.getId(), shortInfo, costs == null ? null : costs.get(ability.getId())));
        }
    }

    protected PlayableObjectStats(final PlayableObjectStats source) {
        for (PlayableObjectRecord rec : source.basicManaAbilities) {
            this.basicManaAbilities.add(rec.copy());
        }
        for (PlayableObjectRecord rec : source.basicPlayAbilities) {
            this.basicPlayAbilities.add(rec.copy());
        }
        for (PlayableObjectRecord rec : source.basicCastAbilities) {
            this.basicCastAbilities.add(rec.copy());
        }
        for (PlayableObjectRecord rec : source.other) {
            this.other.add(rec.copy());
        }
    }

    @Override
    public PlayableObjectStats copy() {
        return new PlayableObjectStats(this);
    }

    public int getPlayableAmount() {
        return this.basicManaAbilities.size()
                + this.basicPlayAbilities.size()
                + this.basicCastAbilities.size()
                + this.other.size();
    }

    public List<String> getPlayableAbilityNames() {
        List<String> all = new ArrayList<>();
        all.addAll(this.basicManaAbilities.stream().map(PlayableObjectRecord::getValue).sorted().collect(Collectors.toList()));
        all.addAll(this.basicPlayAbilities.stream().map(PlayableObjectRecord::getValue).sorted().collect(Collectors.toList()));
        all.addAll(this.basicCastAbilities.stream().map(PlayableObjectRecord::getValue).sorted().collect(Collectors.toList()));
        all.addAll(this.other.stream().map(PlayableObjectRecord::getValue).sorted().collect(Collectors.toList()));
        return all;
    }

    public List<UUID> getPlayableAbilityIds() {
        List<UUID> all = new ArrayList<>();
        all.addAll(this.basicManaAbilities.stream().map(PlayableObjectRecord::getId).collect(Collectors.toList()));
        all.addAll(this.basicPlayAbilities.stream().map(PlayableObjectRecord::getId).collect(Collectors.toList()));
        all.addAll(this.basicCastAbilities.stream().map(PlayableObjectRecord::getId).collect(Collectors.toList()));
        all.addAll(this.other.stream().map(PlayableObjectRecord::getId).collect(Collectors.toList()));
        return all;
    }

    /**
     * The mana cost the playable ability {@code abilityId} will be charged ({@link PlayableObjectRecord#getCost()}),
     * null when none is told.
     */
    public String getCost(UUID abilityId) {
        for (List<PlayableObjectRecord> list : Arrays.asList(basicManaAbilities, basicPlayAbilities, basicCastAbilities, other)) {
            for (PlayableObjectRecord rec : list) {
                if (rec.getId().equals(abilityId)) {
                    return rec.getCost();
                }
            }
        }
        return null;
    }

    public int getPlayableImportantAmount() {
        // return only important abilities (e.g. show it as card icons)
        return this.other.size();
    }
}

class PlayableObjectRecord implements Serializable, Copyable<PlayableObjectRecord> {

    UUID id;
    String value;
    // The mana cost this cast will be charged, before it is cast: the spell's mana cost after X adjusters
    // and every cost modification on the table (reductions such as Metalwork Colossus, affinity, Ugin the
    // Ineffable; increases such as Thalia; the commander tax), as PlayerImpl.canPlay computed it to decide
    // the spell is playable, written by PaidCost.toCast ("{8}", "{2}{W}", "{X}{R}" with X not announced
    // yet, "{0}" when nothing is left to pay). « Et la réduction de coût la dedans ? » (the owner,
    // 29 November): the web client showed the printed cost. null for what is not a spell (a land, an
    // activated ability) and for a spell whose normal cast was not evaluated (only an alternative cost).
    String cost;

    public PlayableObjectRecord(UUID id, String value) {
        this(id, value, null);
    }

    public PlayableObjectRecord(UUID id, String value, String cost) {
        this.id = id;
        this.value = value;
        this.cost = cost;
    }

    private PlayableObjectRecord(final PlayableObjectRecord record) {
        this.id = record.id;
        this.value = record.value;
        this.cost = record.cost;
    }

    public UUID getId() {
        return id;
    }

    public String getValue() {
        return value;
    }

    public String getCost() {
        return cost;
    }

    @Override
    public PlayableObjectRecord copy() {
        return new PlayableObjectRecord(this);
    }
}
