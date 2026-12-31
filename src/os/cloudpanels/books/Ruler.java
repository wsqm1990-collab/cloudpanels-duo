package os.cloudpanels.books;

/** Who knows how much room the letters take, in the typeface of now. */
interface Ruler {
  /** The room of each letter, written like how at this size, from out[at] on. */
  void widths(char[] t, int from, int to, int how, float size, float[] out, int at);

  /** How far they go above the line where they are, and below it. */
  float rise(int how, float size);

  float fall(int how, float size);

  /** The sides of a picture, in points of its own. Null: it is not there, or it is not one. */
  int[] sides(String name);
}
