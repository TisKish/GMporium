import { useEffect, useState } from "react";
import {
  IonButton,
  IonCard,
  IonCardHeader,
  IonCardSubtitle,
  IonCardTitle,
  IonCol,
  IonGrid,
  IonIcon,
  IonInput,
  IonItem,
  IonLabel,
  IonList,
  IonRow,
  IonText,
} from "@ionic/react";
import { api } from "./api";
import {
  CATEGORY_ICONS,
  artisanTools,
  canCraft,
  countOwned,
  maxCraftable,
} from "./inventory";

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is the crafting screen: the recipe book. It opens on a grid
 * of the character's artisan tools (one tile per tool), and tapping
 * a tile shows that tool's recipes as a list. It has four parts:
 *   1. A gold row: how much gold the character carries, with a box to
 *      set it (loot and shopping both land here).
 *   2. The tool grid: one tile per inventory item carrying the
 *      "artisan tool" tag, with how many recipes that tool has. A
 *      tool without the tag never gets a tile.
 *   3. The recipe list: after tapping a tool, its recipes as cards
 *      with ingredients, a quantity stepper, and a Craft button.
 *      Recipes for tools the character does not own never reach this
 *      screen: the backend filters them out.
 *   4. The DM-only "Add recipe" form: the early way to write recipes
 *      into the book. The DM picks the finished item from the catalog,
 *      names the tool, and lists the ingredients.
 *
 * HOW A CRAFT WORKS FROM HERE
 * ---------------------------
 * Tapping Craft sends the recipe and the chosen count to the backend,
 * which checks the tool, every ingredient, and the gold for the whole
 * batch before it takes anything. On success the backend returns the
 * updated character (ingredients spent, gold paid, finished items in
 * the backpack), and onChange() swaps it in, so every count on this
 * screen updates at once. On failure the backend returns an error and
 * nothing changes: the error is shown under the gold row.
 */

export default function CraftingPanel({ character, isDm, onChange }) {
  // The recipes this character may see. null means "still loading";
  // an empty list means "no tool owned yet, so no recipes to show".
  const [recipes, setRecipes] = useState(null);
  // The tool whose recipes are shown, by name, or null for the grid.
  // Tapping a tile sets this; the back button clears it again.
  const [selectedTool, setSelectedTool] = useState(null);
  // The last error (a failed craft, a failed save), or "" when none.
  const [error, setError] = useState("");
  // A short success message after a craft or a new recipe, or "".
  const [notice, setNotice] = useState("");
  // The chosen craft count per recipe, by recipe id. A recipe with
  // no entry here crafts 1 at a time.
  const [quantities, setQuantities] = useState({});
  // The recipe currently being crafted, so its button can be
  // disabled while the backend works. null when nothing is crafting.
  const [craftingId, setCraftingId] = useState(null);
  // The gold box's text, and whether a gold save is running.
  const [goldValue, setGoldValue] = useState(String(character.gold ?? 0));
  const [goldSaving, setGoldSaving] = useState(false);
  // Whether the DM's "Add recipe" form is open.
  const [showAdd, setShowAdd] = useState(false);
  // The "Add recipe" form fields: the recipe name, the tool it needs,
  // how many the craft yields, and the gold cost (blank = free).
  const [form, setForm] = useState({
    name: "",
    toolName: "",
    outputQuantity: 1,
    goldCost: "",
  });
  // The form's ingredient rows: one name and count each. The form
  // starts with one empty row, and the DM adds more as needed.
  const [ingredients, setIngredients] = useState([{ name: "", quantity: 1 }]);
  // The catalog search for the finished item: the typed query, the
  // results, and the picked entry (null until one is picked).
  const [outputQuery, setOutputQuery] = useState("");
  const [outputResults, setOutputResults] = useState([]);
  const [output, setOutput] = useState(null);
  // The form's own error line, and whether a recipe save is running.
  const [formError, setFormError] = useState("");
  const [formSaving, setFormSaving] = useState(false);

  /*
   * LOAD THE VISIBLE RECIPES (ONCE, WHEN THE SCREEN OPENS)
   * -----------------------------------------------------
   * Ask the backend for this character's recipes. The backend only
   * sends the ones whose tool is in the inventory, so this list is
   * already the visible book. A failure shows as an error line.
   */
  useEffect(() => {
    let cancelled = false;
    api
      .listRecipes(character.id)
      .then((list) => {
        if (!cancelled) setRecipes(list);
      })
      .catch((err) => {
        if (!cancelled) setError(err.message);
      });
    return () => {
      cancelled = true;
    };
  }, [character.id]);

  /*
   * KEEP THE GOLD BOX IN STEP WITH THE CHARACTER
   * -------------------------------------------
   * When the character's gold changes (a craft paid for something,
   * a save landed), the box shows the new number. Typing in the box
   * does not change character.gold, so this never clobbers a half
   * typed number.
   */
  useEffect(() => {
    setGoldValue(String(character.gold ?? 0));
  }, [character.gold]);

  /*
   * BACK TO THE GRID WHEN THE CHARACTER CHANGES
   * ------------------------------------------
   * The DM picks a character before this screen, and each character
   * owns different tools. When the character changes, a selected tool
   * from the last character would point at the wrong person's recipes,
   * so the screen goes back to the tool grid.
   */
  useEffect(() => {
    setSelectedTool(null);
  }, [character.id]);

  /*
   * SEARCH THE CATALOG FOR THE FINISHED ITEM (DM FORM ONLY)
   * ------------------------------------------------------
   * While the "Add recipe" form is open and no output is picked yet,
   * the typed query is sent to the catalog search after a 250 ms
   * pause (so every keystroke does not fire a request). Picking a
   * result fills the output in and clears the results.
   */
  useEffect(() => {
    if (!showAdd || output) {
      setOutputResults([]);
      return;
    }
    if (!outputQuery.trim()) {
      setOutputResults([]);
      return;
    }
    const timer = setTimeout(async () => {
      try {
        setOutputResults(await api.searchCatalog(outputQuery.trim()));
      } catch {
        setOutputResults([]);
      }
    }, 250);
    return () => clearTimeout(timer);
  }, [outputQuery, showAdd, output]);

  /*
   * CRAFT (ONE RECIPE, THE CHOSEN COUNT)
   * ------------------------------------
   * Sends the recipe and count to the backend. On success the
   * returned character replaces the old one (onChange), the success
   * line names what was made, and the stepper goes back to 1. On
   * failure the error is shown and nothing changes.
   */
  async function craft(recipe) {
    const qty = quantities[recipe.id] ?? 1;
    setError("");
    setNotice("");
    setCraftingId(recipe.id);
    try {
      const updated = await api.craftRecipe(character.id, recipe.id, qty);
      onChange(updated);
      const made = qty * recipe.outputQuantity;
      setNotice(`Crafted ${made} x ${recipe.output.name}.`);
      setQuantities((q) => ({ ...q, [recipe.id]: 1 }));
    } catch (err) {
      setError(err.message);
    } finally {
      setCraftingId(null);
    }
  }

  /*
   * SAVE GOLD
   * ---------
   * Reads the gold box, checks it is a whole number 0 or more, and
   * sends it to the backend. On success the returned character
   * replaces the old one (onChange). A bad number shows an error
   * instead of calling the backend.
   */
  async function saveGold() {
    const value = parseInt(goldValue, 10);
    if (Number.isNaN(value) || value < 0) {
      setError("Gold must be a whole number, 0 or more.");
      return;
    }
    setError("");
    setGoldSaving(true);
    try {
      const updated = await api.setGold(character.id, value);
      onChange(updated);
    } catch (err) {
      setError(err.message);
    } finally {
      setGoldSaving(false);
    }
  }

  /*
   * RESET THE "ADD RECIPE" FORM
   * ---------------------------
   * Back to a blank form: no name, no tool, one empty ingredient
   * row, no output picked, no search text. Used after a recipe is
   * saved.
   */
  function resetForm() {
    setForm({ name: "", toolName: "", outputQuantity: 1, goldCost: "" });
    setIngredients([{ name: "", quantity: 1 }]);
    setOutputQuery("");
    setOutputResults([]);
    setOutput(null);
    setFormError("");
  }

  /*
   * SAVE A NEW RECIPE (DM ONLY)
   * ---------------------------
   * Checks the form first (a name, a tool, a picked output, at least
   * one named ingredient), then sends it to the backend. A blank gold
   * cost means "free" (null). On success the visible list is
   * reloaded, so the new recipe appears at once when this character
   * owns its tool, the form closes, and the success line names it.
   * On failure the form's own error line explains why.
   */
  async function submitRecipe(e) {
    e.preventDefault();
    setFormError("");
    const rows = ingredients.filter((r) => r.name.trim() !== "");
    if (!form.name.trim()) {
      setFormError("Give the recipe a name.");
      return;
    }
    if (!form.toolName.trim()) {
      setFormError("Name the tool this recipe needs, for example Herbalism Kit.");
      return;
    }
    if (!output) {
      setFormError("Pick the item this recipe makes, from the catalog search below.");
      return;
    }
    if (rows.length === 0) {
      setFormError("Add at least one ingredient.");
      return;
    }
    const goldCost =
      form.goldCost.trim() === "" ? null : parseInt(form.goldCost, 10);
    if (goldCost !== null && (Number.isNaN(goldCost) || goldCost < 0)) {
      setFormError("Gold cost must be a whole number, 0 or more, or blank for free.");
      return;
    }
    setFormSaving(true);
    try {
      await api.createRecipe({
        name: form.name.trim(),
        toolName: form.toolName.trim(),
        outputCatalogItemId: output.id,
        outputQuantity: Math.max(1, parseInt(form.outputQuantity, 10) || 1),
        goldCost,
        ingredients: rows.map((r) => ({
          name: r.name.trim(),
          quantity: Math.max(1, parseInt(r.quantity, 10) || 1),
        })),
      });
      const fresh = await api.listRecipes(character.id);
      setRecipes(fresh);
      setShowAdd(false);
      const savedName = form.name.trim();
      resetForm();
      setNotice(`Recipe "${savedName}" added to the book.`);
    } catch (err) {
      setFormError(err.message);
    } finally {
      setFormSaving(false);
    }
  }

  /*
   * THE TOOLS AND THE RECIPES FOR THE SELECTED ONE
   * ---------------------------------------------
   * tools: the character's artisan tools, from the "artisan tool"
   * tag on their inventory items (see artisanTools() in
   * inventory.js). One tile per tool name.
   * shownRecipes: when a tile is tapped, the loaded recipes whose
   * tool name matches that tile. The backend already filtered the
   * list to tools this character owns, so this is only the
   * per-tool split for the list view.
   */
  const tools = artisanTools(character);
  const shownRecipes = selectedTool
    ? (recipes || []).filter((r) => r.toolName === selectedTool)
    : [];

  /*
   * ONE RECIPE CARD
   * ---------------
   * A plain function (not a separate component) that renders one
   * recipe: its name, what it yields, the ingredient rows with have
   * versus need for the chosen batch (short rows in red), the
   * quantity stepper, and the Craft button. It is used by the list
   * view below, once per recipe of the selected tool.
   */
  function renderRecipeCard(recipe) {
    // The chosen count for this recipe (1 when untouched), the most
    // this character can afford right now, and whether the chosen
    // count is affordable.
    const qty = quantities[recipe.id] ?? 1;
    const max = maxCraftable(recipe, character);
    const affordable = canCraft(recipe, character, qty);
    return (
      <IonCard key={recipe.id} className="recipecard">
        <IonCardHeader>
          <IonCardTitle>
            {recipe.name}
            {recipe.outputQuantity > 1 && ` (makes ${recipe.outputQuantity})`}
          </IonCardTitle>
          <IonCardSubtitle>
            Yields {recipe.outputQuantity} x {recipe.output.name}
            {recipe.goldCost === null || recipe.goldCost === undefined
              ? " · Free"
              : ` · ${recipe.goldCost} gp per craft`}
          </IonCardSubtitle>
        </IonCardHeader>
        {/*
          THE INGREDIENTS
          ---------------
          One row per ingredient: its name, and how many you have
          against how many this batch needs. A short row turns red,
          so the missing piece is obvious at a glance. The "need"
          already multiplies by the chosen count: crafting 3 potions
          needs 6 roots.
        */}
        <IonList>
          {recipe.ingredients.map((ing) => {
            const owned = countOwned(character, ing.itemName);
            const needed = ing.quantity * qty;
            const short = owned < needed;
            return (
              <IonItem key={ing.id}>
                <IonLabel>{ing.itemName}</IonLabel>
                <IonText color={short ? "danger" : undefined}>
                  {owned} / {needed}
                </IonText>
              </IonItem>
            );
          })}
        </IonList>
        {/*
          THE QUANTITY STEPPER AND CRAFT BUTTON
          --------------------------------------
          Minus and plus choose how many copies to craft. Plus stops
          at the most affordable right now, and the line under it
          says what that most is. The Craft button stays greyed out
          while the batch is unaffordable (or while a craft is
          running), so an impossible craft fails before you tap it,
          not after.
        */}
        <div className="qtyrow">
          <IonButton
            size="small"
            disabled={qty <= 1}
            onClick={() =>
              setQuantities((q) => ({
                ...q,
                [recipe.id]: Math.max(1, qty - 1),
              }))
            }
          >
            -
          </IonButton>
          <span className="qtyvalue">{qty}</span>
          <IonButton
            size="small"
            disabled={qty >= max}
            onClick={() =>
              setQuantities((q) => ({
                ...q,
                [recipe.id]: Math.min(max, qty + 1),
              }))
            }
          >
            +
          </IonButton>
          <IonButton
            disabled={!affordable || craftingId === recipe.id}
            onClick={() => craft(recipe)}
          >
            {craftingId === recipe.id ? "Crafting..." : "Craft"}
          </IonButton>
        </div>
        <p className="muted small qtyhint">
          {max === 0
            ? "You cannot craft this right now."
            : `You can craft up to ${max}.`}
        </p>
      </IonCard>
    );
  }

  return (
    <div>
      {/*
        THE GOLD ROW
        ------------
        How much gold this character carries, with a box to set it.
        The number shown is the character's gold; the box is editable
        so loot and shopping land here without DBeaver.
      */}
      <IonCard className="goldcard">
        <IonCardHeader>
          <IonCardTitle>Gold: {character.gold ?? 0} gp</IonCardTitle>
          <IonCardSubtitle>Crafting costs are paid from here</IonCardSubtitle>
        </IonCardHeader>
        <div className="goldrow">
          <IonInput
            label="Set gold"
            labelPlacement="stacked"
            type="number"
            inputmode="numeric"
            min="0"
            value={goldValue}
            onIonInput={(e) => setGoldValue(e.detail.value ?? "")}
          />
          <IonButton onClick={saveGold} disabled={goldSaving}>
            Set
          </IonButton>
        </div>
      </IonCard>

      {error && (
        <IonText color="danger">
          <p>{error}</p>
        </IonText>
      )}
      {notice && (
        <IonText color="success">
          <p>{notice}</p>
        </IonText>
      )}

      {/*
        THE TOOL GRID / THE RECIPE LIST
        ------------------------------
        Two views, one piece of state (selectedTool):
        - Grid (no tool picked): one tile per artisan tool the
          character owns, from the "artisan tool" tag on their
          inventory items. Each tile shows how many recipes that
          tool has. Still loading: a plain line. No tools at all: an
          explanation, not an empty screen.
        - List (a tool picked): a back button to the grid, the tool's
          name, and its recipe cards. A tool with no recipes yet says
          so plainly, so the DM can see it needs a recipe written.
      */}
      {recipes === null ? (
        <p className="muted">Loading recipes...</p>
      ) : selectedTool ? (
        <div>
          <IonButton fill="clear" onClick={() => setSelectedTool(null)}>
            ← All tools
          </IonButton>
          <h3 className="toolheading">{selectedTool}</h3>
          {shownRecipes.length === 0 ? (
            <p className="muted">
              No recipes for {selectedTool} yet.
              {isDm
                ? " Use Add recipe below to write the first one."
                : " Ask the DM to add one."}
            </p>
          ) : (
            shownRecipes.map((recipe) => renderRecipeCard(recipe))
          )}
        </div>
      ) : tools.length === 0 ? (
        <p className="muted">
          No artisan tools yet. A tool only appears here when it carries
          the "artisan tool" tag in your inventory, for example a
          Herbalism Kit. Tag the tool and its tile will show up here.
        </p>
      ) : (
        <IonGrid>
          <IonRow>
            {tools.map((tool) => {
              // How many recipes this tool has, for the tile's
              // subtitle. The recipes are already filtered to tools
              // this character owns, so this is just a count.
              const count = (recipes || []).filter(
                (r) => r.toolName === tool.name
              ).length;
              return (
                <IonCol key={tool.name} size="6">
                  <IonCard
                    className="catcard"
                    onClick={() => setSelectedTool(tool.name)}
                  >
                    <IonCardHeader>
                      <IonIcon icon={CATEGORY_ICONS.TOOL} className="caticon" />
                      <IonCardTitle>{tool.name}</IonCardTitle>
                      <IonCardSubtitle>
                        {count} {count === 1 ? "recipe" : "recipes"}
                      </IonCardSubtitle>
                    </IonCardHeader>
                  </IonCard>
                </IonCol>
              );
            })}
          </IonRow>
        </IonGrid>
      )}

      {/*
        THE DM-ONLY "ADD RECIPE" FORM
        -----------------------------
        Only the DM sees this (App.jsx passes isDm). The form asks for
        the recipe name, the tool it needs, the finished item (picked
        from a catalog search, so the output is always a real catalog
        entry), how many one craft yields, the optional gold cost, and
        the ingredient rows. Saving reloads the visible list.
      */}
      {isDm && (
        <div>
          {!showAdd ? (
            <IonButton expand="block" onClick={() => setShowAdd(true)}>
              Add recipe
            </IonButton>
          ) : (
            <IonCard className="recipecard">
              <IonCardHeader>
                <IonCardTitle>New recipe</IonCardTitle>
                <IonCardSubtitle>
                  One entry in the shared book. Players who own the tool
                  will see it.
                </IonCardSubtitle>
              </IonCardHeader>
              <form onSubmit={submitRecipe}>
                <IonList>
                  <IonItem>
                    <IonInput
                      label="Recipe name"
                      labelPlacement="stacked"
                      placeholder="Brew Healing Potion"
                      value={form.name}
                      onIonInput={(e) =>
                        setForm({ ...form, name: e.detail.value ?? "" })
                      }
                    />
                  </IonItem>
                  <IonItem>
                    <IonInput
                      label="Tool needed"
                      labelPlacement="stacked"
                      placeholder="Herbalism Kit"
                      value={form.toolName}
                      onIonInput={(e) =>
                        setForm({ ...form, toolName: e.detail.value ?? "" })
                      }
                    />
                  </IonItem>
                  {/*
                    THE FINISHED ITEM (CATALOG SEARCH)
                    ----------------------------------
                    The output must be a real catalog item, so the DM
                    searches the catalog and taps a result. The picked
                    item is shown with a Change button; tapping Change
                    clears it and the search starts over.
                  */}
                  {output ? (
                    <IonItem>
                      <IonLabel>
                        Makes: {output.name} ({output.category})
                      </IonLabel>
                      <IonButton
                        size="small"
                        fill="clear"
                        onClick={() => {
                          setOutput(null);
                          setOutputQuery("");
                        }}
                      >
                        Change
                      </IonButton>
                    </IonItem>
                  ) : (
                    <>
                      <IonItem>
                        <IonInput
                          label="Finished item (search the catalog)"
                          labelPlacement="stacked"
                          placeholder="Healing Potion"
                          value={outputQuery}
                          onIonInput={(e) =>
                            setOutputQuery(e.detail.value ?? "")
                          }
                        />
                      </IonItem>
                      {outputResults.map((entry) => (
                        <IonItem
                          key={entry.id}
                          button
                          onClick={() => setOutput(entry)}
                        >
                          <IonLabel>
                            {entry.name} ({entry.category})
                          </IonLabel>
                        </IonItem>
                      ))}
                    </>
                  )}
                  <IonItem>
                    <IonInput
                      label="Makes how many per craft"
                      labelPlacement="stacked"
                      type="number"
                      inputmode="numeric"
                      min="1"
                      value={form.outputQuantity}
                      onIonInput={(e) =>
                        setForm({
                          ...form,
                          outputQuantity: e.detail.value ?? 1,
                        })
                      }
                    />
                  </IonItem>
                  <IonItem>
                    <IonInput
                      label="Gold cost per craft (blank = free)"
                      labelPlacement="stacked"
                      type="number"
                      inputmode="numeric"
                      min="0"
                      placeholder="Free"
                      value={form.goldCost}
                      onIonInput={(e) =>
                        setForm({ ...form, goldCost: e.detail.value ?? "" })
                      }
                    />
                  </IonItem>
                  {/*
                    THE INGREDIENT ROWS
                    -------------------
                    One row per ingredient: the item name (exact, as it
                    appears in the inventory) and how many one craft
                    consumes. Add row grows the list; Remove drops a
                    row (kept when there is more than one).
                  */}
                  {ingredients.map((row, i) => (
                    <IonItem key={i}>
                      <IonInput
                        label={`Ingredient ${i + 1}`}
                        labelPlacement="stacked"
                        placeholder="Mandrake Root"
                        value={row.name}
                        onIonInput={(e) =>
                          setIngredients((rows) =>
                            rows.map((r, j) =>
                              j === i
                                ? { ...r, name: e.detail.value ?? "" }
                                : r
                            )
                          )
                        }
                      />
                      <IonInput
                        label="Each craft uses"
                        labelPlacement="stacked"
                        type="number"
                        inputmode="numeric"
                        min="1"
                        value={row.quantity}
                        onIonInput={(e) =>
                          setIngredients((rows) =>
                            rows.map((r, j) =>
                              j === i
                                ? {
                                    ...r,
                                    quantity: e.detail.value ?? 1,
                                  }
                                : r
                            )
                          )
                        }
                      />
                      {ingredients.length > 1 && (
                        <IonButton
                          size="small"
                          fill="clear"
                          color="danger"
                          onClick={() =>
                            setIngredients((rows) =>
                              rows.filter((_, j) => j !== i)
                            )
                          }
                        >
                          Remove
                        </IonButton>
                      )}
                    </IonItem>
                  ))}
                </IonList>
                <div className="qtyrow">
                  <IonButton
                    size="small"
                    onClick={() =>
                      setIngredients((rows) => [
                        ...rows,
                        { name: "", quantity: 1 },
                      ])
                    }
                  >
                    Add ingredient
                  </IonButton>
                  <IonButton type="submit" disabled={formSaving}>
                    {formSaving ? "Saving..." : "Save recipe"}
                  </IonButton>
                  <IonButton
                    size="small"
                    fill="clear"
                    onClick={() => {
                      setShowAdd(false);
                      resetForm();
                    }}
                  >
                    Cancel
                  </IonButton>
                </div>
                {formError && (
                  <IonText color="danger">
                    <p>{formError}</p>
                  </IonText>
                )}
              </form>
            </IonCard>
          )}
        </div>
      )}
    </div>
  );
}
