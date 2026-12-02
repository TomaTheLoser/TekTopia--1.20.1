package net.tangotek.tektopia;

public enum EntityTagType {
   VILLAGER("villager", "\u00a72"),
   BUTCHERED("butchered", "\u00a71");

   public final String tag;
   public final String colorPrefx;

   EntityTagType(String tag, String colorPrefix) {
      this.tag = tag;
      this.colorPrefx = colorPrefix;
   }
}
