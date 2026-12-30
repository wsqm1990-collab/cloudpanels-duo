package os.cloudpanels.play;

import java.util.*;
import os.cloudpanels.cloude.T;

/** What each drawing of the buttons is called, and the groups in which he finds them. */
final class Meaning {
  /** The names of a group, and what each drawing of it is called. */
  private static final Map<String, String> CALLED = new LinkedHashMap<>();
  static final Map<String, List<String>> GROUPS = new LinkedHashMap<>();

  private static void group(String name, String... signs) {
    List<String> l = new ArrayList<>();
    for (int i = 0; i < signs.length; i += 2) {
      l.add(signs[i]);
      CALLED.put(signs[i], signs[i + 1]);
    }
    GROUPS.put(name, l);
  }

  static {
    group(T.s("Fighting"), "punch", T.s("Punch"), "kick", T.s("Kick"), "uppercut", T.s("Uppercut"), "back-attack", T.s("Hit behind"), "flying-kick", T.s("Flying kick"), "sweep", T.s("Leg sweep"), "knee", T.s("Knee strike"), "headbutt", T.s("Headbutt"), "spin", T.s("Spin attack"), "ram", T.s("Charge at"), "combo", T.s("Combo"), "grab", T.s("Grab"), "throw", T.s("Throw"), "special", T.s("Special"), "block", T.s("Block"), "counter", T.s("Counter"));
    group(T.s("Weapons"), "sword", T.s("Sword"), "knife", T.s("Knife"), "axe", T.s("Axe"), "hammer", T.s("Hammer"), "spear", T.s("Spear"), "whip", T.s("Whip"), "bow", T.s("Bow"), "shuriken", T.s("Shuriken"), "gun", T.s("Gun"), "shoot", T.s("Shoot"), "aim", T.s("Aim"), "reload", T.s("Reload"), "bomb", T.s("Bomb"), "missile", T.s("Missile"), "beam", T.s("Beam"), "charge", T.s("Charge"));
    group(T.s("Body"), "jump", T.s("Jump"), "high-jump", T.s("High jump"), "run", T.s("Run"), "dash", T.s("Dash"), "roll", T.s("Roll"), "crouch", T.s("Crouch"), "slide", T.s("Slide"), "climb", T.s("Climb"), "swim", T.s("Swim"), "fly", T.s("Fly"), "teleport", T.s("Teleport"), "push", T.s("Push"), "toss", T.s("Toss"), "ride", T.s("Ride"));
    group(T.s("Talk and use"), "talk", T.s("Talk"), "hand", T.s("Pick up"), "use", T.s("Use"), "search", T.s("Search"), "enter", T.s("Enter"), "exit", T.s("Exit"), "key", T.s("Unlock"), "confirm", T.s("Confirm"), "cancel", T.s("Cancel"), "back", T.s("Back"), "menu", T.s("Menu"), "map", T.s("Map"), "bag", T.s("Bag"), "swap", T.s("Swap"), "party", T.s("Party"), "eye", T.s("Look~2"), "look-up", T.s("Look up"), "camera", T.s("Camera"), "book", T.s("Book"), "music", T.s("Music~2"), "dig", T.s("Dig"), "build", T.s("Build"), "sleep", T.s("Sleep"), "pet", T.s("Pet"));
    group(T.s("Magic and items"), "magic", T.s("Magic"), "summon", T.s("Summon"), "fire", T.s("Fire"), "ice", T.s("Ice"), "bolt", T.s("Lightning"), "water", T.s("Water"), "heal", T.s("Heal"), "heart", T.s("Life"), "potion", T.s("Potion"), "coin", T.s("Coin"), "star", T.s("Star"));
    group(T.s("Machines"), "accelerate", T.s("Accelerate"), "brake", T.s("Brake"), "nitro", T.s("Nitro"), "gear-up", T.s("Gear up"), "gear-down", T.s("Gear down"), "horn", T.s("Horn"), "car", T.s("Car"), "wheel", T.s("Steering"), "plane", T.s("Plane"));
    group(T.s("Ball"), "ball", T.s("Ball"), "pass", T.s("Pass"), "shot", T.s("Kick the ball"), "tackle", T.s("Tackle"), "racket", T.s("Racket"));
    group(T.s("Arrows"), "up", T.s("Up"), "down", T.s("Down"), "left", T.s("Left"), "right", T.s("Right"), "turn-left", T.s("Turn left"), "turn-right", T.s("Turn right"), "drop", T.s("Drop"), "play", T.s("Start"), "pause", T.s("Pause"), "select", T.s("Select"));
  }

  /** What a drawing is called, in his language. */
  static String of(String sign) {
    String s = CALLED.get(sign);
    return s == null ? "" : s;
  }

  /** Every drawing that is in some group, to be sure that none was forgotten. */
  static Set<String> all() {
    return Collections.unmodifiableSet(CALLED.keySet());
  }

  private Meaning() {}
}
