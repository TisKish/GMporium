/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * Every backend call the app makes lives in this one file, so no
 * screen ever talks to the backend directly. There are only two kinds
 * of calls left, because the app is now inventory only:
 *   - listCharacters(): get the characters you may see, each one with
 *     its full inventory attached. The backend already filters this
 *     list: the DM gets the whole party, a player gets only their own
 *     character. This call also doubles as the login check.
 *   - the item calls (addItem, dropItem, equipItem, unequipItem,
 *     useItem, useCharge, refillCharges, setQuantity): change one
 *     item. Every one of them returns the UPDATED
 *     character, so the screen can swap it straight in with no extra
 *     request.
 *   - the character calls (switchWeaponSet, refillAllCharges): change
 *     the character as a whole (flip the weapon set, refill every
 *     charged item at once). They return the updated character too.
 *
 * The old calls are gone: damage, heal, long rest, and use/restore
 * resource belonged to the character sheet, which is scrapped. The
 * backend still has those endpoints, but nothing here calls them.
 * If sheets ever come back, those functions come back here too.
 *
 * The catalog calls (searchCatalog, addFromCatalog) are the "item
 * database" half of the Add Item screen: search the shared catalog of
 * standard items, and add one to a character. The catalog search is a
 * GET, so it never changes anything; adding one returns the updated
 * character, like every other item call.
 *
 * HOW THE CALLS TRAVEL
 * --------------------
 * Web dev: the Vite dev server proxies /api/* to the Spring Boot
 * backend (see vite.config.js), so these are same-origin fetches with
 * no CORS headaches. Capacitor (phone): the app needs an absolute URL
 * to a backend the phone can reach (your PC's LAN IP on the same
 * Wi-Fi, or a deployed backend later). Resolution order: a server URL
 * saved in the app (login screen, native only) wins, then VITE_API_URL
 * baked in at build time, then relative paths.
 *
 * AUTH
 * ----
 * HTTP Basic, credentials kept in memory only (never in localStorage).
 * That is fine for local dev; a deployed app would use a session
 * cookie or token instead.
 */

let credentials = null;

// Where the API lives. See the "how the calls travel" note above.
function apiBase() {
  return localStorage.getItem("apiBase") || import.meta.env.VITE_API_URL || "";
}

export function setCredentials(username, password) {
  credentials = btoa(`${username}:${password}`);
}

export function clearCredentials() {
  credentials = null;
}

/*
 * REQUEST: THE ONE FETCH HELPER
 * -----------------------------
 * Every call below goes through here. It attaches the login header,
 * sends the request, and turns a bad answer into a plain error message:
 *   - 401 means the username or password was wrong.
 *   - 403 means you are logged in but not allowed to touch that
 *     character or item (for example, another player's item).
 *   - anything else that failed carries the backend's own error text
 *     when it has one, or a plain "Request failed (status)" fallback.
 * A 204 answer means "success, no content to return", so we return
 * null instead of trying to read a body that is not there.
 */
async function request(path, options = {}) {
  const res = await fetch(`${apiBase()}${path}`, {
    ...options,
    headers: {
      "Content-Type": "application/json",
      ...(credentials ? { Authorization: `Basic ${credentials}` } : {}),
      ...options.headers,
    },
  });
  if (res.status === 401) throw new Error("Bad username or password");
  if (res.status === 403) throw new Error("You don't have access to that");
  if (!res.ok) {
    const body = await res.json().catch(() => ({}));
    throw new Error(body.error || `Request failed (${res.status})`);
  }
  if (res.status === 204) return null;
  return res.json();
}

export const api = {
  // List the characters you may see, with their inventories attached.
  listCharacters: () => request("/api/characters"),

  // Add a new item to a character's inventory. Returns the updated character.
  addItem: (characterId, item) =>
    request(`/api/characters/${characterId}/items`, {
      method: "POST",
      body: JSON.stringify(item),
    }),

  // Drop (delete) an item. Returns the updated character.
  dropItem: (id) =>
    request(`/api/items/${id}`, { method: "DELETE" }),

  // Equip an item into a slot (for example, a sword to MAIN_HAND).
  // Returns the updated character.
  equipItem: (id, slot) =>
    request(`/api/items/${id}/equip`, {
      method: "POST",
      body: JSON.stringify({ slot }),
    }),

  // Unequip an item back to the backpack. Returns the updated character.
  unequipItem: (id) =>
    request(`/api/items/${id}/unequip`, { method: "POST" }),

  // Switch the character's active weapon set (1 or 2), Diablo style.
  // Only the main hand and off hand change; armor stays put, and no
  // item is equipped or unequipped by this call. Returns the updated
  // character, whose activeWeaponSet tells the doll which set to show.
  switchWeaponSet: (characterId, weaponSet) =>
    request(`/api/characters/${characterId}/weapon-set`, {
      method: "POST",
      body: JSON.stringify({ weaponSet }),
    }),

  // Use one charge of a consumable (a potion, a ration, and so on).
  // Returns the updated character.
  useItem: (id) =>
    request(`/api/items/${id}/use`, { method: "POST" }),

  // Spend one charge of an item (a wand, a staff, and so on). The
  // charge count drops by 1; the quantity never changes, and the item
  // stays in the backpack at zero until it is refilled. Returns the
  // updated character.
  useCharge: (id) =>
    request(`/api/items/${id}/use-charge`, { method: "POST" }),

  // Refill an item's charges back to full (its max). Returns the
  // updated character.
  refillCharges: (id) =>
    request(`/api/items/${id}/refill-charges`, { method: "POST" }),

  // Set how many of an item a stack holds (rations x5 to x3). At
  // zero the stack is removed entirely, the same as using the last
  // potion. Returns the updated character.
  setQuantity: (id, quantity) =>
    request(`/api/items/${id}/quantity`, {
      method: "POST",
      body: JSON.stringify({ quantity }),
    }),

  // Refill EVERY charged item a character owns back to full, in one
  // go. Returns the updated character.
  refillAllCharges: (characterId) =>
    request(`/api/characters/${characterId}/refill-charges`, { method: "POST" }),

  // Search the shared item catalog (the standard items). An empty
  // query browses instead: with a category it browses that category,
  // without one it browses the whole catalog. Returns up to 20
  // entries, each with its description, price, and tags.
  searchCatalog: (query, category) =>
    request(
      `/api/catalog/search?q=${encodeURIComponent(query ?? "")}` +
        (category ? `&category=${encodeURIComponent(category)}` : "")
    ),

  // Add a catalog item to a character's inventory. Only the catalog
  // entry's id and the quantity travel: the backend copies the name,
  // price, description, effect text, max charges, and tags from the
  // catalog itself. Returns the updated character.
  addFromCatalog: (characterId, catalogItemId, quantity) =>
    request(`/api/characters/${characterId}/items/from-catalog`, {
      method: "POST",
      body: JSON.stringify({ catalogItemId, quantity }),
    }),

  // List the crafting recipes this character may see: only the ones
  // whose tool is in their inventory. The backend does the
  // filtering, so a recipe for a tool the player does not own never
  // reaches the app. Returns the visible recipes, each with its
  // ingredients and the catalog item it yields.
  listRecipes: (characterId) =>
    request(`/api/characters/${characterId}/recipes`),

  // Run a recipe a number of times (for example 3, to brew 3 potions
  // at once). The backend checks the tool and every ingredient for
  // the whole batch before it takes anything. Returns the updated
  // character, with the ingredients spent and the finished items in
  // the inventory.
  craftRecipe: (characterId, recipeId, quantity) =>
    request(`/api/characters/${characterId}/recipes/${recipeId}/craft`, {
      method: "POST",
      body: JSON.stringify({ quantity }),
    }),

  // Add a recipe to the shared recipe book (DM only). The body holds
  // the name, the tool (by exact item name), the catalog item one
  // craft yields, the output count, and the ingredient list. Returns
  // the saved recipe.
  createRecipe: (recipe) =>
    request(`/api/recipes`, {
      method: "POST",
      body: JSON.stringify(recipe),
    }),

  // Attune to an item, taking one of the character's three
  // attunement slots. Only an item carrying the "attunement" tag may
  // be attuned, and a fourth attunement is refused. Returns the
  // updated character.
  attuneItem: (itemId) =>
    request(`/api/items/${itemId}/attune`, { method: "POST" }),

  // Break the attunement to an item, freeing its slot for another
  // item. Returns the updated character.
  unattuneItem: (itemId) =>
    request(`/api/items/${itemId}/unattune`, { method: "POST" }),
};
