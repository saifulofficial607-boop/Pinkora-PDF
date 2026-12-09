package com.example.util

import androidx.compose.runtime.compositionLocalOf
import com.example.model.AppLanguage

data class LocalizedStrings(
    val appName: String,
    val tagline: String,
    val navHome: String,
    val navMyFiles: String,
    val navTools: String,
    val navSettings: String,
    val scanDocument: String,
    val galleryToPdf: String,
    val createPdf: String,
    val myPdfs: String,
    val recentFiles: String,
    val upgradePremium: String,
    val profile: String,
    val signIn: String,
    val continueGuest: String,
    val settings: String,
    val language: String,
    val appearance: String,
    val freePlan: String,
    val premiumPlan: String,
    val recycleBin: String,
    val favorites: String
)

object AppStringsCatalog {
    private val english = LocalizedStrings(
        appName = "Pinkora PDF",
        tagline = "Scan. Create. Save. Share.",
        navHome = "Home",
        navMyFiles = "My Files",
        navTools = "Tools",
        navSettings = "Settings",
        scanDocument = "Scan Document",
        galleryToPdf = "Gallery to PDF",
        createPdf = "Create PDF",
        myPdfs = "My PDFs",
        recentFiles = "Recent Documents",
        upgradePremium = "Upgrade to Premium",
        profile = "Profile",
        signIn = "Continue with Google",
        continueGuest = "Continue as guest",
        settings = "Settings",
        language = "App Language",
        appearance = "Appearance",
        freePlan = "Free Plan",
        premiumPlan = "Premium Active",
        recycleBin = "Recycle Bin",
        favorites = "Favorites"
    )

    private val bengali = LocalizedStrings(
        appName = "Pinkora PDF",
        tagline = "স্ক্যান করুন। তৈরি করুন। সেভ ও শেয়ার করুন।",
        navHome = "হোম",
        navMyFiles = "আমার ফাইল",
        navTools = "টুলস",
        navSettings = "সেটিংস",
        scanDocument = "ডকুমেন্ট স্ক্যান",
        galleryToPdf = "গ্যালারি থেকে PDF",
        createPdf = "PDF তৈরি করুন",
        myPdfs = "আমার PDF",
        recentFiles = "সাম্প্রতিক ডকুমেন্ট",
        upgradePremium = "প্রিমিয়াম আপগ্রেড",
        profile = "প্রোফাইল",
        signIn = "Google দিয়ে সাইন ইন",
        continueGuest = "গেস্ট হিসেবে চালিয়ে যান",
        settings = "সেটিংস",
        language = "অ্যাপের ভাষা",
        appearance = "থিম / অ্যাপিয়ারেন্স",
        freePlan = "ফ্রি প্ল্যান",
        premiumPlan = "প্রিমিয়াম সক্রিয়",
        recycleBin = "রিসাইকেল বিন",
        favorites = "পছন্দসই"
    )

    private val hindi = LocalizedStrings(
        appName = "Pinkora PDF",
        tagline = "स्कैन करें। बनाएं। सेव और शेयर करें।",
        navHome = "होम",
        navMyFiles = "मेरी फाइलें",
        navTools = "टूल्स",
        navSettings = "सेटिंग्स",
        scanDocument = "दस्तावेज़ स्कैन करें",
        galleryToPdf = "गैलरी से PDF",
        createPdf = "PDF बनाएं",
        myPdfs = "मेरी PDFs",
        recentFiles = "हाल के दस्तावेज़",
        upgradePremium = "प्रीमियम अपग्रेड करें",
        profile = "प्रोफ़ाइल",
        signIn = "Google से साइन इन करें",
        continueGuest = "गेस्ट के रूप में जारी रखें",
        settings = "सेटिंग्स",
        language = "ऐप की भाषा",
        appearance = "थीम / रूप",
        freePlan = "फ्री प्लान",
        premiumPlan = "प्रीमियम सक्रिय",
        recycleBin = "रीसायकल बिन",
        favorites = "पसंदीदा"
    )

    fun forLanguage(lang: AppLanguage): LocalizedStrings = when (lang) {
        AppLanguage.ENGLISH -> english
        AppLanguage.BENGALI -> bengali
        AppLanguage.HINDI -> hindi
    }
}

val LocalAppStrings = compositionLocalOf { AppStringsCatalog.forLanguage(AppLanguage.ENGLISH) }
