// Mock data for Lylac One pharmacy marketplace

export const HEALTH_CONCERNS = [
  { id: 'fever', name: 'Fever', emoji: '🤒' },
  { id: 'cold', name: 'Cold', emoji: '🤧' },
  { id: 'cough', name: 'Cough', emoji: '😷' },
  { id: 'diabetes', name: 'Diabetes', emoji: '💉' },
  { id: 'bp', name: 'Blood Pressure', emoji: '❤️' },
  { id: 'pain', name: 'Pain Relief', emoji: '💊' },
  { id: 'stomach', name: 'Stomach Care', emoji: '🫀' },
  { id: 'skin', name: 'Skin', emoji: '✨' },
  { id: 'eye', name: 'Eye Care', emoji: '👁️' },
  { id: 'immunity', name: 'Immunity', emoji: '🛡️' },
];

export const PHARMACIES = [
  {
    id: 'ph-1',
    slug: 'apollo-247',
    name: 'Apollo 24|7 Pharmacy',
    image: 'https://images.pexels.com/photos/32116001/pexels-photo-32116001.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=650&w=940',
    logo: 'A',
    rating: 4.8,
    reviews: 2340,
    distance: '0.8 km',
    deliveryTime: '15 min',
    isOpen: true,
    freeDelivery: true,
    minOrder: 99,
    discount: '20% OFF',
    categories: ['Prescription', 'OTC', 'Wellness'],
    address: 'MG Road, Bengaluru',
    hours: '24 hours',
  },
  {
    id: 'ph-2',
    slug: 'medplus',
    name: 'MedPlus Health Store',
    image: 'https://images.pexels.com/photos/37126968/pexels-photo-37126968.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=650&w=940',
    logo: 'M',
    rating: 4.6,
    reviews: 1820,
    distance: '1.2 km',
    deliveryTime: '22 min',
    isOpen: true,
    freeDelivery: true,
    minOrder: 149,
    discount: '15% OFF',
    categories: ['Prescription', 'Baby Care', 'Nutrition'],
    address: 'Koramangala, Bengaluru',
    hours: '8 AM - 11 PM',
  },
  {
    id: 'ph-3',
    slug: 'wellness-forever',
    name: 'Wellness Forever',
    image: 'https://images.pexels.com/photos/33016276/pexels-photo-33016276.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=650&w=940',
    logo: 'W',
    rating: 4.7,
    reviews: 980,
    distance: '1.5 km',
    deliveryTime: '25 min',
    isOpen: true,
    freeDelivery: false,
    minOrder: 199,
    discount: '10% OFF',
    categories: ['Ayurvedic', 'Personal Care', 'Vitamins'],
    address: 'Indiranagar, Bengaluru',
    hours: '9 AM - 10 PM',
  },
  {
    id: 'ph-4',
    slug: 'netmeds-local',
    name: 'Netmeds Local',
    image: 'https://images.pexels.com/photos/8667531/pexels-photo-8667531.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=650&w=940',
    logo: 'N',
    rating: 4.5,
    reviews: 1560,
    distance: '2.1 km',
    deliveryTime: '30 min',
    isOpen: true,
    freeDelivery: true,
    minOrder: 99,
    discount: '25% OFF',
    categories: ['Prescription', 'Diabetes', 'Heart'],
    address: 'HSR Layout, Bengaluru',
    hours: '7 AM - 12 AM',
  },
  {
    id: 'ph-5',
    slug: '1mg-pharmacy',
    name: '1mg Pharmacy',
    image: 'https://images.pexels.com/photos/32116001/pexels-photo-32116001.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=650&w=940',
    logo: '1',
    rating: 4.9,
    reviews: 3200,
    distance: '2.4 km',
    deliveryTime: '35 min',
    isOpen: false,
    freeDelivery: true,
    minOrder: 199,
    discount: '18% OFF',
    categories: ['Prescription', 'Lab Tests', 'Consultation'],
    address: 'Whitefield, Bengaluru',
    hours: '8 AM - 10 PM',
  },
];

export const OFFERS = [
  { id: 'off-1', title: 'FLAT 25% OFF', subtitle: 'On all Vitamins & Supplements', code: 'HEALTH25', bg: 'linear-gradient(135deg,#a855f7,#ec4899)' },
  { id: 'off-2', title: 'FREE Delivery', subtitle: 'On orders above ₹299', code: 'FREEDEL', bg: 'linear-gradient(135deg,#14b8a6,#10b981)' },
  { id: 'off-3', title: '₹100 OFF', subtitle: 'First Order Discount', code: 'FIRST100', bg: 'linear-gradient(135deg,#f59e0b,#f97316)' },
  { id: 'off-4', title: 'Buy 2 Get 1', subtitle: 'On Personal Care items', code: 'B2G1', bg: 'linear-gradient(135deg,#f43f5e,#ef4444)' },
];

export const SERVICES = [
  { id: 'sv-1', name: 'Doctor Consultation', icon: 'Stethoscope', desc: 'Talk to a doctor in 15 min', color: 'bg-blue-50 text-blue-600' },
  { id: 'sv-2', name: 'Lab Tests', icon: 'FlaskConical', desc: 'Home sample collection', color: 'bg-purple-50 text-purple-600' },
  { id: 'sv-3', name: 'Health Records', icon: 'FolderHeart', desc: 'Digital vault', color: 'bg-emerald-50 text-emerald-600' },
  { id: 'sv-4', name: 'Medicine Reminder', icon: 'Bell', desc: 'Never miss a dose', color: 'bg-amber-50 text-amber-600' },
  { id: 'sv-5', name: 'Refill Prescription', icon: 'RefreshCw', desc: 'One-tap reorder', color: 'bg-rose-50 text-rose-600' },
  { id: 'sv-6', name: 'Health Articles', icon: 'BookOpen', desc: 'Expert-verified content', color: 'bg-cyan-50 text-cyan-600' },
];

export const ARTICLES = [
  { id: 'ar-1', title: '10 Foods That Boost Immunity Naturally', image: 'https://images.pexels.com/photos/7460048/pexels-photo-7460048.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=400&w=600', category: 'Nutrition', readTime: '5 min' },
  { id: 'ar-2', title: 'Managing Diabetes: A Complete Guide', image: 'https://images.pexels.com/photos/3873150/pexels-photo-3873150.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=400&w=600', category: 'Diabetes', readTime: '8 min' },
  { id: 'ar-3', title: 'Winter Skincare: Doctor Approved Tips', image: 'https://images.pexels.com/photos/31406904/pexels-photo-31406904.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=400&w=600', category: 'Skin Care', readTime: '4 min' },
];

export const TRENDING_SEARCHES = ['Dolo 650', 'Vitamin C', 'Blood Pressure Monitor', 'Insulin', 'Face Wash', 'Protein Powder'];

// Extra store details keyed by pharmacy id


