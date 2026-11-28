package com.freshmart.app.domain;

import androidx.annotation.NonNull;

/**
 * Live Membership Pricing Calculator supporting all 5 FreshMart membership tiers:
 * Basic (₹0), Bronze (₹49), Silver (₹99), Gold (₹199), Platinum (₹349).
 *
 * Benefits:
 * - Basic:    0% off + 0% cashback
 * - Bronze:   2% off + 0.5% cashback
 * - Silver:   3% off + 1% cashback
 * - Gold:     6% off + 2% cashback
 * - Platinum: 10% off + 4% cashback + always-free delivery
 *
 * Durations: 1, 3, 6, 12 months -> Duration discounts: 0%, 5%, 10%, 15%.
 * Family: 4 included, extra member ₹79/month each.
 * Add-ons/month: Priority delivery ₹49, Birthday bonus ₹19, Extra cashback ₹39.
 * Yearly billing (12 months): extra 5% off.
 *
 * Formula: (plan*months + extraMembers*79*months + addons*months) - durationDiscount - yearlyDiscount.
 */
public final class MembershipPricingCalculator {
    public static final int INCLUDED_FAMILY_MEMBERS = 4;
    public static final double EXTRA_MEMBER_MONTHLY_PRICE = 79.0;
    public static final double ADDON_PRIORITY_DELIVERY_MONTHLY = 49.0;
    public static final double ADDON_BIRTHDAY_BONUS_MONTHLY = 19.0;
    public static final double ADDON_EXTRA_CASHBACK_MONTHLY = 39.0;

    public static final class Breakdown {
        public final String planCode;
        public final String planName;
        public final double monthlyPlanPrice;
        public final int durationMonths;
        public final int extraFamilyMembers;
        public final boolean priorityDelivery;
        public final boolean birthdayBonus;
        public final boolean extraCashback;

        public final double planSubtotal;
        public final double extraFamilySubtotal;
        public final double addonsSubtotal;
        public final double grossTotal;
        public final double durationDiscountPercent;
        public final double durationDiscountAmount;
        public final double yearlyDiscountPercent;
        public final double yearlyDiscountAmount;
        public final double finalPayable;

        public final double storeDiscountPercent;
        public final double cashbackPercent;
        public final boolean freeDelivery;

        Breakdown(
                String planCode, String planName, double monthlyPlanPrice, int durationMonths, int extraFamilyMembers,
                boolean priorityDelivery, boolean birthdayBonus, boolean extraCashback,
                double planSubtotal, double extraFamilySubtotal, double addonsSubtotal, double grossTotal,
                double durationDiscountPercent, double durationDiscountAmount,
                double yearlyDiscountPercent, double yearlyDiscountAmount, double finalPayable,
                double storeDiscountPercent, double cashbackPercent, boolean freeDelivery
        ) {
            this.planCode = planCode;
            this.planName = planName;
            this.monthlyPlanPrice = monthlyPlanPrice;
            this.durationMonths = durationMonths;
            this.extraFamilyMembers = extraFamilyMembers;
            this.priorityDelivery = priorityDelivery;
            this.birthdayBonus = birthdayBonus;
            this.extraCashback = extraCashback;
            this.planSubtotal = planSubtotal;
            this.extraFamilySubtotal = extraFamilySubtotal;
            this.addonsSubtotal = addonsSubtotal;
            this.grossTotal = grossTotal;
            this.durationDiscountPercent = durationDiscountPercent;
            this.durationDiscountAmount = durationDiscountAmount;
            this.yearlyDiscountPercent = yearlyDiscountPercent;
            this.yearlyDiscountAmount = yearlyDiscountAmount;
            this.finalPayable = finalPayable;
            this.storeDiscountPercent = storeDiscountPercent;
            this.cashbackPercent = cashbackPercent;
            this.freeDelivery = freeDelivery;
        }
    }

    private MembershipPricingCalculator() {}

    @NonNull
    public static String getPlanDisplayName(@NonNull String planCode) {
        return switch (planCode.toUpperCase()) {
            case "BRONZE" -> "Bronze";
            case "SILVER" -> "Silver";
            case "GOLD" -> "Gold";
            case "PLATINUM" -> "Platinum";
            default -> "Basic";
        };
    }

    public static double getPlanMonthlyPrice(@NonNull String planCode) {
        return switch (planCode.toUpperCase()) {
            case "BRONZE" -> 49.0;
            case "SILVER" -> 99.0;
            case "GOLD" -> 199.0;
            case "PLATINUM" -> 349.0;
            default -> 0.0;
        };
    }

    public static double getPlanDiscountPercent(@NonNull String planCode) {
        return switch (planCode.toUpperCase()) {
            case "BRONZE" -> 2.0;
            case "SILVER" -> 3.0;
            case "GOLD" -> 6.0;
            case "PLATINUM" -> 10.0;
            default -> 0.0;
        };
    }

    public static double getPlanCashbackPercent(@NonNull String planCode) {
        return switch (planCode.toUpperCase()) {
            case "BRONZE" -> 0.5;
            case "SILVER" -> 1.0;
            case "GOLD" -> 2.0;
            case "PLATINUM" -> 4.0;
            default -> 0.0;
        };
    }

    public static double getDurationDiscountPercent(int months) {
        return switch (months) {
            case 3 -> 5.0;
            case 6 -> 10.0;
            case 12 -> 15.0;
            default -> 0.0;
        };
    }

    @NonNull
    public static Breakdown calculate(
            @NonNull String planCode,
            int durationMonths,
            int extraFamilyMembers,
            boolean priorityDelivery,
            boolean birthdayBonus,
            boolean extraCashback
    ) {
        String normalizedCode = planCode.toUpperCase();
        String displayName = getPlanDisplayName(normalizedCode);
        int safeMonths = (durationMonths == 3 || durationMonths == 6 || durationMonths == 12) ? durationMonths : 1;
        int safeExtra = Math.max(0, Math.min(extraFamilyMembers, 10));

        double monthlyPlan = getPlanMonthlyPrice(normalizedCode);
        double monthlyAddons = (priorityDelivery ? ADDON_PRIORITY_DELIVERY_MONTHLY : 0.0)
                + (birthdayBonus ? ADDON_BIRTHDAY_BONUS_MONTHLY : 0.0)
                + (extraCashback ? ADDON_EXTRA_CASHBACK_MONTHLY : 0.0);

        double planSubtotal = round2(monthlyPlan * safeMonths);
        double extraFamilySubtotal = round2(safeExtra * EXTRA_MEMBER_MONTHLY_PRICE * safeMonths);
        double addonsSubtotal = round2(monthlyAddons * safeMonths);
        double grossTotal = round2(planSubtotal + extraFamilySubtotal + addonsSubtotal);

        double durationPct = getDurationDiscountPercent(safeMonths);
        double durationDiscount = round2(grossTotal * (durationPct / 100.0));

        double afterDuration = round2(grossTotal - durationDiscount);
        double yearlyPct = (safeMonths == 12) ? 5.0 : 0.0;
        double yearlyDiscount = round2(afterDuration * (yearlyPct / 100.0));

        double finalPayable = Math.max(0.0, round2(grossTotal - durationDiscount - yearlyDiscount));

        double storeDiscountPct = getPlanDiscountPercent(normalizedCode);
        double totalCashbackPct = getPlanCashbackPercent(normalizedCode) + (extraCashback ? 2.0 : 0.0);
        boolean freeDelivery = "PLATINUM".equals(normalizedCode) || priorityDelivery;

        return new Breakdown(
                normalizedCode, displayName, monthlyPlan, safeMonths, safeExtra,
                priorityDelivery, birthdayBonus, extraCashback,
                planSubtotal, extraFamilySubtotal, addonsSubtotal, grossTotal,
                durationPct, durationDiscount, yearlyPct, yearlyDiscount, finalPayable,
                storeDiscountPct, totalCashbackPct, freeDelivery
        );
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
