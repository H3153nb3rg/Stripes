package stripes.core;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import wavegen.core.ParamDef;

/**
 * What the dice must leave alone: single values or whole groups. A locked
 * group also keeps its random picture. Locks belong to the running program,
 * not to a design, so undo and loading do not change them.
 */
public final class Locks {
  /** Values that are not sliders but are rolled too, with their group. */
  private static final String[][] CHOICES = {
    { "distribution", Params.LAYOUT }, { "order", Params.COLOR }, { "scheme", Params.HARMONY }
  };
  private final Set<String> keys = ConcurrentHashMap.newKeySet(), groups = ConcurrentHashMap.newKeySet();

  public boolean has(String key) { return keys.contains(key) || groups.contains(groupOf(key)); }
  public boolean isEmpty() { return keys.isEmpty() && groups.isEmpty(); }
  public boolean hasGroup(String group) { return groups.contains(group); }

  public void toggleGroup(String group) {
    if (!groups.remove(group)) {
      groups.add(group);
      keys.removeIf(k -> groupOf(k).equals(group));
    }
  }

  /** Opening one value of a locked group leaves its other values locked. */
  public void toggle(String key) {
    String group = groupOf(key);
    if (groups.remove(group)) {
      for (ParamDef d : Params.ALL) if (d.group.equals(group)) keys.add(d.key);
      for (String[] c : CHOICES) if (c[1].equals(group)) keys.add(c[0]);
    }
    if (!keys.remove(key)) keys.add(key);
  }

  private static String groupOf(String key) {
    for (String[] c : CHOICES) if (c[0].equals(key)) return c[1];
    return Params.def(key).group;
  }
}
