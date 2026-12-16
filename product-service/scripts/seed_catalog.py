#!/usr/bin/env python3
"""Restore 100 KKart sample listings per supported category in local PostgreSQL.

Re-runnable: existing sample listings are matched by name and brand. This also
sets all existing catalog product stock values to 200, per the project request.
"""
from __future__ import annotations

import os
import subprocess

CATALOG = {
    "MOBILE": (("5G Smartphone", "Android Smartphone", "Camera Smartphone", "Long Battery Smartphone", "Compact Smartphone"), 9999, 48000, ("photo-1511707171634-5f897ff02aa9", "photo-1598327105666-5b89351aff97")),
    "LAPTOP": (("Everyday Laptop", "Creator Laptop", "Business Laptop", "Lightweight Laptop", "Performance Laptop"), 28999, 115000, ("photo-1496181133206-80ce9b88a853", "photo-1517336714731-489689fd1ca8")),
    "TABLET": (("Wi-Fi Tablet", "Study Tablet", "Media Tablet", "Compact Tablet", "Productivity Tablet"), 8999, 65000, ("photo-1544244015-0df4b3ffc6b0", "photo-1561154464-82e9adf32764")),
    "SMART_WATCH": (("Fitness Smartwatch", "AMOLED Smartwatch", "GPS Smartwatch", "Everyday Smartwatch", "Classic Smartwatch"), 1499, 24999, ("photo-1523275335684-37898b6baf30", "photo-1508685096489-7aacd43bd3b1")),
    "HEADPHONES": (("Wireless Headphones", "Noise Control Headphones", "Studio Headphones", "Bluetooth Earbuds", "Over-Ear Headphones"), 699, 18999, ("photo-1505740420928-5e560c06d30e", "photo-1505751172876-fa1923c5c528")),
    "CAMERA": (("Mirrorless Camera", "Compact Digital Camera", "Travel Camera", "Creator Camera", "Action Camera"), 5999, 94999, ("photo-1516035069371-29a1b244cc32", "photo-1510127034890-ba27508e9f1c")),
    "MEN_FASHION": (("Cotton Crew T-Shirt", "Casual Oxford Shirt", "Everyday Chinos", "Zip Hoodie", "Lightweight Jacket"), 399, 6999, ("photo-1523381210434-271e8be1f52b", "photo-1512436991641-6745cdb1723f")),
    "WOMEN_FASHION": (("Everyday Kurta", "Cotton Dress", "Relaxed Top", "Lightweight Cardigan", "Casual Trousers"), 499, 8999, ("photo-1483985988355-763728e1935b", "photo-1490481651871-ab68de25d43d")),
    "FOOTWEAR": (("Everyday Sneakers", "Walking Shoes", "Casual Slip-Ons", "Training Shoes", "Classic Sandals"), 599, 8999, ("photo-1542291026-7eec264c27ff", "photo-1460353581641-37baddab0fa2")),
    "BEAUTY": (("Daily Face Cleanser", "Hydrating Moisturizer", "Broad Spectrum Sunscreen", "Gentle Shampoo", "Nourishing Lip Balm"), 99, 2499, ("photo-1596462502278-27bfdc403348", "photo-1608248543803-ba4f8c70ae0b")),
    "GROCERY": (("Wholegrain Rice", "Roasted Snack Mix", "Premium Tea Blend", "Cold-Pressed Cooking Oil", "Breakfast Oats"), 59, 1299, ("photo-1542838132-92c53300491e", "photo-1540189549336-e6e99c3679fe")),
    "HOME_KITCHEN": (("Non-Stick Cookware Set", "Storage Container Set", "Stainless Steel Bottle", "Ceramic Dinner Set", "Kitchen Organizer"), 199, 5999, ("photo-1556911220-e15b29be8c8f", "photo-1494438639946-1ebd1d20bf85")),
    "FURNITURE": (("Compact Study Desk", "Accent Chair", "Bedside Table", "Storage Bookcase", "Lounge Sofa"), 1999, 49999, ("photo-1555041469-a586c61ea9bc", "photo-1494438639946-1ebd1d20bf85")),
    "BOOKS": (("Mystery Paperback", "Personal Growth Guide", "Science Reader", "Cookbook", "Illustrated Storybook"), 149, 1499, ("photo-1544947950-fa07a98d237f", "photo-1512820790803-83ca734da794")),
    "TOYS": (("Building Block Set", "Learning Activity Kit", "Soft Plush Toy", "Strategy Board Game", "Creative Art Set"), 199, 4999, ("photo-1558060370-d644479cb6f7", "photo-1560961911-ba7ef651a56c")),
    "SPORTS": (("Training Yoga Mat", "Adjustable Dumbbell", "Football", "Cycling Helmet", "Resistance Band Set"), 199, 7999, ("photo-1517836357463-d25dfeac3438", "photo-1518611012118-696072aa579a")),
    "ELECTRONICS": (("USB-C Hub", "Portable SSD", "Wireless Keyboard", "Wi-Fi Router", "Bluetooth Speaker"), 399, 24999, ("photo-1519389950473-47ba0277781c", "photo-1496181133206-80ce9b88a853")),
    "APPLIANCES": (("Mixer Grinder", "Air Fryer", "Rice Cooker", "Steam Iron", "Induction Cooktop"), 999, 19999, ("photo-1556911220-e15b29be8c8f", "photo-1585659722983-3a675dabf23d")),
    "AUTOMOTIVE": (("Car Phone Mount", "Portable Tyre Inflator", "Seat Organizer", "LED Headlamp Pair", "Vehicle Cleaning Kit"), 199, 9999, ("photo-1492144534655-ae79c964c9d7", "photo-1503376780353-7e6692767b70")),
    "HEALTH": (("Digital Thermometer", "Reusable Hot Water Bag", "First Aid Kit", "Pill Organizer", "Digital Weighing Scale"), 99, 3999, ("photo-1576091160399-112ba8d25d1d", "photo-1505751172876-fa1923c5c528")),
    "PET_SUPPLIES": (("Adjustable Pet Harness", "Washable Pet Bed", "Interactive Cat Toy", "Stainless Pet Bowl", "Grooming Brush"), 149, 4999, ("photo-1548199973-03cce0bbc87b", "photo-1583337130417-3346a1be7dee")),
}

COLORS = ["Graphite", "Midnight Blue", "Silver", "Forest Green", "Rose", "Sandstone", "Cloud White", "Charcoal", "Ocean Teal", "Burgundy"]
DETAILS = {
    "MOBILE": ["6.5-inch display, 8 GB memory, 128 GB storage, dual SIM and USB-C charging", "6.7-inch display, 8 GB memory, 256 GB storage, dual SIM and fast charging", "6.4-inch display, 6 GB memory, 128 GB storage and all-day battery profile"],
    "LAPTOP": ["15.6-inch Full HD display, 16 GB memory, 512 GB SSD and Wi-Fi connectivity", "14-inch display, 16 GB memory, 1 TB SSD and a backlit keyboard", "15.6-inch display, 8 GB memory, 512 GB SSD and a lightweight chassis"],
    "TABLET": ["10.4-inch display, 6 GB memory, 128 GB storage and USB-C charging", "11-inch display, 8 GB memory, 256 GB storage and Wi-Fi connectivity", "8.7-inch display, 4 GB memory, 64 GB storage and stereo speakers"],
    "SMART_WATCH": ["1.8-inch touch display, activity tracking, sleep summaries and phone notifications", "AMOLED display, heart-rate tracking, multiple workout modes and water-resistant design", "GPS route tracking, step counter, sleep monitoring and magnetic charging"],
    "HEADPHONES": ["Bluetooth wireless playback, built-in microphone and cushioned ear pads", "Active noise reduction, USB-C charging and up to 30 hours of claimed playback", "Low-latency mode, touch controls and a compact charging case"],
    "CAMERA": ["24 MP sensor, 4K video recording, autofocus and USB-C connectivity", "20 MP sensor, optical image stabilization and a 3-inch preview screen", "Compact body, 4K video, built-in flash and wireless file transfer"],
    "MEN_FASHION": ["regular fit, breathable cotton blend and machine-washable care", "relaxed fit, soft woven fabric and everyday layering design", "classic fit with reinforced seams and easy-care fabric"],
    "WOMEN_FASHION": ["regular fit, breathable fabric and an all-day comfort cut", "relaxed silhouette, soft-touch fabric and versatile styling", "lightweight construction with an easy-care finish"],
    "FOOTWEAR": ["cushioned insole, flexible outsole and a breathable upper", "lightweight sole, padded collar and everyday walking support", "durable grip pattern, comfortable lining and lace-up fit"],
    "BEAUTY": ["daily-use formula, convenient 100 ml pack and clear ingredient labeling", "gentle personal-care formula, travel-friendly packaging and easy application", "lightweight texture, everyday routine use and sealed retail packaging"],
    "GROCERY": ["sealed food-grade pack, pantry-friendly storage and clear net-weight labeling", "carefully packed ingredients, resealable pouch and kitchen cupboard storage", "everyday pantry staple in a sealed pack with batch and date labeling"],
    "HOME_KITCHEN": ["durable everyday construction, easy-clean finish and compact storage", "food-safe materials, stackable design and dishwasher-friendly care", "space-saving design, sturdy build and convenient everyday use"],
    "FURNITURE": ["space-conscious design, sturdy frame and easy-to-clean surface", "flat-pack construction, clear assembly guide and durable finish", "compact proportions, practical storage and a neutral home finish"],
    "BOOKS": ["paperback format, readable print and a portable everyday size", "illustrated edition, durable cover and a family-friendly reading format", "well-bound print edition designed for home and travel reading"],
    "TOYS": ["age-appropriate play set, smooth edges and easy-to-store pieces", "creative activity kit with reusable components and clear instructions", "durable materials, engaging play and convenient storage packaging"],
    "SPORTS": ["everyday training design, durable materials and easy-clean care", "lightweight construction, secure grip and a portable carry profile", "home fitness accessory with adjustable fit and compact storage"],
    "ELECTRONICS": ["USB-C connectivity, compact form factor and plug-and-play setup", "wireless connectivity, energy-efficient operation and a quick-start guide", "durable enclosure, everyday device compatibility and included cable"],
    "APPLIANCES": ["compact countertop design, multiple operating modes and easy-clean surfaces", "energy-conscious everyday operation, safety shutoff and simple controls", "stainless finish, practical capacity and removable washable parts"],
    "AUTOMOTIVE": ["universal fit, durable materials and tool-free installation", "12 V vehicle compatibility, compact storage and a simple setup guide", "weather-resistant finish, secure mounting and everyday vehicle use"],
    "HEALTH": ["clear digital display, simple controls and a compact home-care design", "reusable construction, easy-clean surface and convenient home storage", "everyday wellness accessory with simple instructions and portable packaging"],
    "PET_SUPPLIES": ["durable pet-safe materials, easy-clean care and everyday home use", "adjustable sizing, secure fittings and comfortable contact surfaces", "sturdy construction, washable components and convenient storage"],
}

def quote(value: str) -> str:
    return "'" + value.replace("'", "''") + "'"

def main() -> None:
    values = []
    for category_number, (category, (types, low, high, photos)) in enumerate(CATALOG.items(), 1):
        for i in range(1, 101):
            product_type = types[(i - 1) % len(types)]
            color = COLORS[(i - 1) % len(COLORS)]
            name = f"KKart {category.replace('_', ' ').title()} {product_type} Series {i:03d} - {color}"
            model = f"{category.replace('_', ' ').title()} Demo {i:03d}"
            description = (f"{product_type} from the KKart sample catalog, model {model}. "
                           f"{DETAILS[category][(i - 1) % len(DETAILS[category])]}. "
                           f"Finish/variant: {color}. Sample specifications and listing for local storefront development.")
            price = low + ((i * (category_number * 37 + 53)) % (high - low))
            image = f"https://images.unsplash.com/{photos[(i - 1) % len(photos)]}?auto=format&fit=crop&w=900&q=82"
            values.append("(" + ", ".join([quote(name), quote(description), f"{price:.2f}", quote("KKart Demo"), quote(category), "200", quote(image)]) + ")")
    sql = f"""
BEGIN;
UPDATE products SET stock_quantity=200, version=version+1, updated_at=NOW();
WITH incoming(name,description,price,brand,category,stock_quantity,image_url) AS (VALUES {', '.join(values)})
INSERT INTO products(name,description,price,brand,category,stock_quantity,image_url,active,version,created_at,updated_at)
SELECT i.name,i.description,i.price::numeric(12,2),i.brand,i.category,i.stock_quantity,i.image_url,TRUE,0,NOW(),NOW()
FROM incoming i
WHERE NOT EXISTS (SELECT 1 FROM products p WHERE lower(p.name)=lower(i.name) AND lower(p.brand)=lower(i.brand));
COMMIT;
"""
    env = os.environ.copy()
    env.setdefault("PGHOST", "localhost")
    env.setdefault("PGPORT", "5432")
    env.setdefault("PGDATABASE", "product_service_db")
    env.setdefault("PGUSER", "devuser")
    env.setdefault("PGPASSWORD", "devpass")
    subprocess.run(["psql", "-v", "ON_ERROR_STOP=1"], input=sql, text=True, env=env, check=True)
    print(f"Restored {len(values)} sample products across {len(CATALOG)} categories.")

if __name__ == "__main__":
    main()
