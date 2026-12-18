// Icons that data can name, such as a category's or a store feature's icon (plan module 7.5).
// Importing the whole icon set put every icon in the first page load; only these are bundled
// now. NamedIcon (shared/components/NamedIcon.tsx) shows the caller's fallback icon for a
// name that is not listed here.
import {
  Apple, Award, Baby, BadgePercent, Bell, BookOpen, Clock, Droplet, FileText, FlaskConical,
  Flower, FolderHeart, Heart, HeartHandshake, HeartPulse, Leaf, PhoneCall, Pill, PillBottle,
  Recycle, RefreshCw, Scissors, ShieldCheck, Sparkles, Stethoscope, Sun, Truck, User, Users,
  Wind, Zap, Activity, Ambulance, BriefcaseMedical, Cross, Eye, Hospital, Smile, Star,
  Syringe, Thermometer, Tablets, Bandage, Brain, Bone, Dumbbell, type LucideIcon,
} from "lucide-react";

export const NAMED_ICONS: Record<string, LucideIcon> = {
  Apple, Award, Baby, BadgePercent, Bell, BookOpen, Clock, Droplet, FileText, FlaskConical,
  Flower, FolderHeart, Heart, HeartHandshake, HeartPulse, Leaf, PhoneCall, Pill, PillBottle,
  Recycle, RefreshCw, Scissors, ShieldCheck, Sparkles, Stethoscope, Sun, Truck, User, Users,
  Wind, Zap, Activity, Ambulance, BriefcaseMedical, Cross, Eye, Hospital, Smile, Star,
  Syringe, Thermometer, Tablets, Bandage, Brain, Bone, Dumbbell,
};
