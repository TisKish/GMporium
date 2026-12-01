import {
  IonCard,
  IonCardHeader,
  IonCardSubtitle,
  IonCardTitle,
  IonCol,
  IonGrid,
  IonIcon,
  IonProgressBar,
  IonRow,
  IonText,
} from "@ionic/react";
import { CATEGORIES, CATEGORY_ICONS, CATEGORY_LABELS } from "./inventory";

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is the category grid: the screen you see after tapping
 * "Inventory" on the landing screen. It shows one big tile for each
 * of the seven item categories (Weapons, Armor, Consumables, Gear,
 * Tools, Treasure, Misc), and every item in the character's inventory
 * is sorted onto exactly one of those tiles.
 *
 * Each tile shows:
 *   - an icon for the category (from CATEGORY_ICONS in inventory.js),
 *   - the category name,
 *   - how many items are in that category,
 *   - how much those items weigh in total.
 * A tile with zero items is still shown (and still tappable), so you
 * can open it and add the first item in that category.
 *
 * Tapping a tile calls onSelect(category). App.jsx listens for that
 * and opens the CategoryView screen for that one category. This file
 * does not fetch anything and does not change anything: it only reads
 * the character it was given and shows the counts.
 */

export default function CategoryGrid({ character, onSelect }) {
  /*
   * COUNTING ITEMS PER CATEGORY
   * ---------------------------
   * Go through every item the character owns and count them by
   * category. Equipped items count too: a sword you are holding is
   * still a weapon, and it still belongs on the Weapons tile.
   * The result is a small lookup table like { WEAPON: 2, GEAR: 1 }.
   * Categories with no items simply do not appear in the table yet,
   * so the tile code below treats a missing entry as 0.
   */
  const counts = {};
  const weights = {};
  character.items.forEach((item) => {
    counts[item.category] = (counts[item.category] || 0) + 1;
    weights[item.category] =
      (weights[item.category] || 0) + item.weight * item.quantity;
  });

  /*
   * THE WEIGHT BAR (TOP OF THE SCREEN)
   * ---------------------------------
   * The character's total carried weight against their carrying
   * capacity (strength x 15 lb, worked out by the backend and sent
   * with the character). The bar fills up as the backpack gets
   * heavier, and turns red when the character is carrying too much.
   * This is the only place the capacity rule is shown now that the
   * character sheet is gone.
   */
  const capacity = character.carryingCapacity ?? 0;
  const totalWeight = character.totalWeight ?? 0;
  const weightPct = capacity > 0 ? Math.min(100, (totalWeight / capacity) * 100) : 0;
  const overCapacity = capacity > 0 && totalWeight > capacity;

  return (
    <div>
      {/*
        THE GRID OF CATEGORY TILES
        --------------------------
        One tile per category, two tiles across on a phone (size="6"
        means 6 of 12 columns, so two fit per row). Each tile is an
        IonCard, and tapping it opens that category. The whole card is
        the button: there is no separate "open" button to hunt for.
      */}
      <IonGrid>
        <IonRow>
          {CATEGORIES.map((cat) => (
            <IonCol key={cat} size="6">
              <IonCard className="catcard" onClick={() => onSelect(cat)}>
                <IonCardHeader>
                  {/*
                    THE TILE ICON
                    -------------
                    The picture for this category, looked up by category
                    name in CATEGORY_ICONS (inventory.js). It sits above
                    the name, centered, and its size and color come from
                    the .catcard rules in index.css. Change the icon by
                    changing the map in inventory.js, not this line.
                  */}
                  <IonIcon icon={CATEGORY_ICONS[cat]} className="caticon" />
                  <IonCardTitle>{CATEGORY_LABELS[cat]}</IonCardTitle>
                  <IonCardSubtitle>
                    {counts[cat] || 0} {(counts[cat] || 0) === 1 ? "item" : "items"}
                    {" · "}
                    {weights[cat] || 0} lb
                  </IonCardSubtitle>
                </IonCardHeader>
              </IonCard>
            </IonCol>
          ))}
        </IonRow>
      </IonGrid>

      {/*
        THE WEIGHT BAR
        --------------
        Shown under the grid. "totalWeight / capacity lb" is the plain
        text version of the same numbers, for when the bar alone is not
        clear enough.
      */}
      <IonProgressBar
        value={weightPct / 100}
        color={overCapacity ? "danger" : "primary"}
      />
      <IonText color={overCapacity ? "danger" : "medium"}>
        <p>
          {totalWeight} / {capacity} lb
          {overCapacity && " — encumbered!"}
        </p>
      </IonText>
    </div>
  );
}
