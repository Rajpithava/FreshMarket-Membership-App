package com.freshmart.app.data.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

import java.util.ArrayList;
import java.util.List;

@Keep
@IgnoreExtraProperties
public class Product {
    @DocumentId
    private String id;
    private String name;
    private String nameGu;
    private String categoryId;
    private String categoryName;
    private String unit;
    private String description;
    private double price;
    private double mrp;
    private int stock;
    private int popularity;
    private double ratingAvg;
    private int ratingCount;
    private String imageUrl;
    private List<String> galleryUrls;
    private boolean featured;
    private boolean bestSeller;
    private boolean onOffer;
    private String offerBadge;
    private boolean active;
    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public Product() {
        this.galleryUrls = new ArrayList<>();
        this.active = true;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name != null ? name : ""; }
    public void setName(String name) { this.name = name; }

    public String getNameGu() { return nameGu != null && !nameGu.isEmpty() ? nameGu : getName(); }
    public void setNameGu(String nameGu) { this.nameGu = nameGu; }

    public String getCategoryId() { return categoryId != null ? categoryId : ""; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName != null ? categoryName : ""; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getUnit() { return unit != null ? unit : ""; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getDescription() { return description != null ? description : ""; }
    public void setDescription(String description) { this.description = description; }

    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public double getMrp() { return mrp; }
    public void setMrp(double mrp) { this.mrp = mrp; }

    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    public int getPopularity() { return popularity; }
    public void setPopularity(int popularity) { this.popularity = popularity; }

    public double getRatingAvg() { return ratingAvg; }
    public void setRatingAvg(double ratingAvg) { this.ratingAvg = ratingAvg; }

    public int getRatingCount() { return ratingCount; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }

    public String getImageUrl() { return imageUrl != null ? imageUrl : ""; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public List<String> getGalleryUrls() {
        return galleryUrls != null ? galleryUrls : new ArrayList<>();
    }
    public void setGalleryUrls(List<String> galleryUrls) { this.galleryUrls = galleryUrls; }

    public boolean isFeatured() { return featured; }
    public void setFeatured(boolean featured) { this.featured = featured; }

    public boolean isBestSeller() { return bestSeller; }
    public void setBestSeller(boolean bestSeller) { this.bestSeller = bestSeller; }

    public boolean isOnOffer() { return onOffer; }
    public void setOnOffer(boolean onOffer) { this.onOffer = onOffer; }

    public String getOfferBadge() { return offerBadge != null ? offerBadge : ""; }
    public void setOfferBadge(String offerBadge) { this.offerBadge = offerBadge; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }

    public String getLocalizedName(String languageCode) {
        return "gu".equals(languageCode) ? getNameGu() : getName();
    }
}
