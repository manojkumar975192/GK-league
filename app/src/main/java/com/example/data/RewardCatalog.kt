package com.example.data

object RewardCatalog {
    val items: List<RewardCatalogItem> = listOf(
        // Gift Cards (1,000 points = ₹50 worth)
        RewardCatalogItem(
            id = "gc_bookstore_5",
            title = "₹50 தமிழ் & கல்வி புத்தக வவுச்சர்",
            subtitle = "போட்டித் தேர்வு, இலக்கியம் & மின்-புத்தகங்களுக்கு பயன்படுத்தலாம் (1,000 புள்ளி = ₹50)",
            category = RewardCategory.GIFT_CARD,
            pointsCost = 1000L,
            badgeText = "₹50 மதிப்பு"
        ),
        RewardCatalogItem(
            id = "gc_student_store_10",
            title = "₹100 மாணவர் கிஃப்ட் கார்டு",
            subtitle = "எழுதுபொருட்கள் மற்றும் ஆன்லைன் பாடநெறிகளுக்கான பரிசு அட்டை (2,000 புள்ளி = ₹100)",
            category = RewardCategory.GIFT_CARD,
            pointsCost = 2000L,
            badgeText = "₹100 மதிப்பு"
        ),
        RewardCatalogItem(
            id = "gc_mega_scholar_25",
            title = "₹250 சிறப்பு கல்வி கிஃப்ட் கார்டு",
            subtitle = "புத்தகங்கள், செயலிகள் & கல்வி உபகரணங்களுக்கான உயர்தர வவுச்சர் (5,000 புள்ளி = ₹250)",
            category = RewardCategory.GIFT_CARD,
            pointsCost = 5000L,
            badgeText = "₹250 மதிப்பு"
        ),

        // Tech Accessories (1,000 points = ₹50 worth)
        RewardCatalogItem(
            id = "tech_usb_lamp",
            title = "LED ரீசார்ஜ் படிப்பு விளக்கு (₹150 மதிப்பு)",
            subtitle = "இரவு நேரப் படிப்பிற்கான கண் பாதுகாப்பு LED விளக்கு • 3,000 புள்ளி",
            category = RewardCategory.TECH_ACCESSORY,
            pointsCost = 3000L,
            badgeText = "₹150 மதிப்பு"
        ),
        RewardCatalogItem(
            id = "tech_wireless_earbuds",
            title = "வயர்லெஸ் இயர்பட்ஸ் — Studio Lite (₹300 மதிப்பு)",
            subtitle = "ஆன்லைன் வகுப்புகள் மற்றும் கவனம் செலுத்தி படிக்க உதவும் • 6,000 புள்ளி",
            category = RewardCategory.TECH_ACCESSORY,
            pointsCost = 6000L,
            badgeText = "₹300 மதிப்பு"
        ),
        RewardCatalogItem(
            id = "tech_smart_stylus",
            title = "டேப்லெட் ஸ்மார்ட் ஸ்டைலஸ் பேனா (₹500 மதிப்பு)",
            subtitle = "குறிப்புகள் மற்றும் வரைபடங்கள் வரைய துல்லியமான ஸ்டைலஸ் • 10,000 புள்ளி",
            category = RewardCategory.TECH_ACCESSORY,
            pointsCost = 10000L,
            badgeText = "₹500 மதிப்பு"
        ),

        // Winner Certificates
        RewardCatalogItem(
            id = "cert_verified_scholar",
            title = "தமிழ் அறிஞர் சான்றிதழ் + ₹50 வவுச்சர்",
            subtitle = "உங்கள் பெயர் மற்றும் பள்ளி விவரங்களுடன் சான்றிதழ் மற்றும் ₹50 கல்வி வவுச்சர்",
            category = RewardCategory.WINNER_CERTIFICATE,
            pointsCost = 1000L,
            badgeText = "₹50 தொகுப்பு"
        ),
        RewardCatalogItem(
            id = "cert_monthly_champion",
            title = "மாதாந்திர வெற்றியாளர் சான்றிதழ்",
            subtitle = "மாதத்தின் முதல் 3 இடங்களைப் பிடிக்கும் மாணவர்களுக்கான இலவச அதிகாரப்பூர்வ சான்றிதழ்",
            category = RewardCategory.WINNER_CERTIFICATE,
            pointsCost = 0L,
            badgeText = "மாத டாப் 3 இலவசம்",
            requiresMonthlyTopRank = true
        )
    )

    val practiceCategories: List<String> = listOf(
        "தமிழ் இலக்கியம் & திருக்குறள்",
        "தமிழ்நாடு வரலாறு & பண்பாடு",
        "அறிவியல் & தொழில்நுட்பம்",
        "இந்தியா & உலக புவியியல்",
        "அரசியல் & நடப்பு நிகழ்வுகள்",
        "விண்வெளி & இயற்கை"
    )
}
