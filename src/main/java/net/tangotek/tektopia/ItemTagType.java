package net.tangotek.tektopia;

public enum ItemTagType {
   VILLAGER("villager", "\u00a72"),
   STRUCTURE("struct", "");

   public final String tag;
   public final String colorPrefix;

   ItemTagType(String tag, String colorPrefix) {
      this.tag = tag;
      this.colorPrefix = colorPrefix;
   }
}
