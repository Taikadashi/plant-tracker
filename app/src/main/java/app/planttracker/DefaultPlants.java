package app.planttracker;

/** The starter list of plants, grouped by category. Loaded once when the app is first opened. */
final class DefaultPlants {
    private DefaultPlants() {}

    static final String[][] GROUPS = {
        {"Vegetables",
            "Artichoke", "Arugula", "Asparagus", "Beet", "Bell pepper", "Bok choy", "Broccoli",
            "Brussels sprouts", "Cabbage", "Carrot", "Cauliflower", "Celery", "Chard", "Collard greens",
            "Corn", "Cucumber", "Eggplant", "Garlic", "Green beans", "Kale", "Leek", "Lettuce",
            "Mushroom", "Okra", "Onion", "Parsnip", "Peas", "Potato", "Pumpkin", "Radish",
            "Red onion", "Spinach", "Squash", "Sweet potato", "Tomato", "Turnip", "Zucchini"},
        {"Fruits",
            "Apple", "Apricot", "Avocado", "Banana", "Blackberry", "Blueberry", "Cantaloupe",
            "Cherry", "Clementine", "Coconut", "Cranberry", "Date", "Fig", "Grape", "Grapefruit",
            "Kiwi", "Lemon", "Lime", "Mango", "Nectarine", "Olive", "Orange", "Papaya", "Peach",
            "Pear", "Pineapple", "Plum", "Pomegranate", "Raisin", "Raspberry", "Strawberry",
            "Watermelon"},
        {"Whole grains",
            "Barley", "Brown rice", "Buckwheat", "Bulgur", "Millet", "Oats", "Quinoa", "Rye",
            "Spelt", "Whole wheat", "Wild rice"},
        {"Legumes",
            "Black beans", "Chickpeas", "Edamame", "Kidney beans", "Lentils", "Pinto beans",
            "Soybeans / tofu", "White beans", "Peanuts"},
        {"Nuts & seeds",
            "Almonds", "Brazil nuts", "Cashews", "Chia seeds", "Flaxseed", "Hazelnuts",
            "Hemp seeds", "Pecans", "Pistachios", "Pumpkin seeds", "Sesame seeds",
            "Sunflower seeds", "Walnuts"},
        {"Herbs & spices",
            "Basil", "Black pepper", "Cilantro", "Cinnamon", "Cumin", "Dill", "Ginger", "Mint",
            "Oregano", "Parsley", "Paprika", "Rosemary", "Thyme", "Turmeric"},
        {"Other",
            "Coffee", "Cocoa / dark chocolate", "Green tea", "Black tea", "Maple syrup", "Seaweed"},
    };
}
