package fi.tuska.beerclock.drinks.mix

import fi.tuska.beerclock.bac.BacFormulas
import fi.tuska.beerclock.database.GetMixedDrinkOverviews
import fi.tuska.beerclock.database.KeyedObject
import fi.tuska.beerclock.database.MixedDrink
import fi.tuska.beerclock.database.MixedDrinkComponent
import fi.tuska.beerclock.drinks.BasicDrinkInfo
import fi.tuska.beerclock.drinks.Category
import fi.tuska.beerclock.images.DrinkImage
import fi.tuska.beerclock.settings.UserPreferences
import fi.tuska.beerclock.util.CommonIgnoredOnParcel
import fi.tuska.beerclock.util.CommonParcelable
import fi.tuska.beerclock.util.CommonParcelize
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
@CommonParcelize
data class MixedDrinkInfo(
    val id: Long? = null,
    val name: String,
    val instructions: String? = null,
    val image: DrinkImage = DrinkImage.CAT_PUNCHES,
    val category: Category? = Category.COCKTAILS,
    // Content-derived so equal-content objects compare equal (DB rows override
    // with the stable "$id-$version" key)
    val key: String = "$id-$name-$instructions-${image.name}-$category",
) : KeyedObject(), CommonParcelable {

    @Transient
    internal override val identityKey: String = key

    fun asDrinkInfo(): BasicDrinkInfo {
        return BasicDrinkInfo(
            key = key,
            name = name,
            image = image,
            category = category,
            abvPercentage = 0.0,
            quantityCl = 0.0,
        )
    }

    companion object {
        fun fromRecord(record: MixedDrink): MixedDrinkInfo = MixedDrinkInfo(
            id = record.id,
            name = record.name,
            instructions = record.instructions,
            image = DrinkImage.forName(record.image),
            category = record.category?.let(Category::forName),
            key = "${record.id}-${record.version}",
        )
    }
}


@CommonParcelize
data class MixedDrinkOverview(
    val info: MixedDrinkInfo,
    val quantityLiters: Double,
    val alcoholLiters: Double,
) : KeyedObject(), CommonParcelable {
    @CommonIgnoredOnParcel
    val key = info.key

    internal override val identityKey: String get() = info.key

    fun asDrinkInfo(): BasicDrinkInfo {
        return BasicDrinkInfo(
            key = key,
            name = info.name,
            image = info.image,
            category = info.category,
            abvPercentage = if (quantityLiters > 0.0) 100.0 * alcoholLiters / quantityLiters else 0.0,
            quantityCl = quantityLiters * 100.0,
        )
    }

    companion object {
        fun fromRecord(record: GetMixedDrinkOverviews): MixedDrinkOverview =
            MixedDrinkOverview(
                MixedDrinkInfo(
                    id = record.id,
                    name = record.name ?: "",
                    instructions = record.instructions,
                    image = record.image?.let(DrinkImage::forName) ?: DrinkImage.GENERIC_DRINK,
                    category = record.category?.let(Category::forName),
                    key = "${record.id}-${record.version}",
                ),
                quantityLiters = record.quantity_liters ?: 0.0,
                alcoholLiters = record.alcohol_liters ?: 0.0,
            )
    }
}


@Serializable
@CommonParcelize
data class MixedDrinkItem(
    val id: Long? = null,
    val name: String,
    val abvPercentage: Double,
    val quantityCl: Double,
    // Content-derived so equal-content objects compare equal (DB rows override
    // with the stable "$id-$version" key)
    val key: String = "$id-$name-$abvPercentage-$quantityCl",
) : KeyedObject(), CommonParcelable {

    @Transient
    internal override val identityKey: String = key

    @Transient
    @CommonIgnoredOnParcel
    val totalAlcoholGrams =
        BacFormulas.getAlcoholGrams(quantityCl = quantityCl, abvPercentage = abvPercentage)

    fun units(prefs: UserPreferences): Double =
        BacFormulas.getUnitsFromAlcoholWeight(totalAlcoholGrams, prefs)

    companion object {
        fun fromRecord(record: MixedDrinkComponent): MixedDrinkItem = MixedDrinkItem(
            id = record.id,
            name = record.name,
            abvPercentage = record.abv,
            quantityCl = record.quantity_liters * 100.0,
            key = "${record.id}-${record.version}",
        )
    }
}


@Serializable
@CommonParcelize
data class MixedDrink(
    val info: MixedDrinkInfo,
    val items: List<MixedDrinkItem>,
) : CommonParcelable {
    @Transient
    @CommonIgnoredOnParcel
    val id = info.id
    @Transient
    @CommonIgnoredOnParcel
    val key = info.key

    @Transient
    @CommonIgnoredOnParcel
    val totalQuantityCl = items.sumOf { it.quantityCl }
    @Transient
    @CommonIgnoredOnParcel
    val totalAlcoholGrams = items.sumOf { it.totalAlcoholGrams }
    @Transient
    @CommonIgnoredOnParcel
    val totalAlcoholCl = items.sumOf { it.quantityCl * it.abvPercentage / 100.0 }
    @Transient
    @CommonIgnoredOnParcel
    val totalAbv = if (totalQuantityCl > 0) (totalAlcoholCl / totalQuantityCl) * 100.0 else 0.0

    fun totalUnits(prefs: UserPreferences): Double =
        BacFormulas.getUnitsFromAlcoholWeight(totalAlcoholGrams, prefs)

    fun asDrinkInfo(): BasicDrinkInfo {
        return BasicDrinkInfo(
            key = key,
            name = info.name,
            image = info.image,
            category = info.category,
            abvPercentage = totalAbv,
            quantityCl = totalQuantityCl,
        )
    }
}
