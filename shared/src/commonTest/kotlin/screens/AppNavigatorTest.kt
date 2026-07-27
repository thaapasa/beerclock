package fi.tuska.beerclock.screens

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import fi.tuska.beerclock.drinks.Category
import kotlin.test.Test
import kotlin.test.assertEquals

class AppNavigatorTest {

    private fun stackOf(vararg destinations: Destination): NavBackStack<NavKey> =
        NavBackStack(*destinations)

    @Test
    fun pushAddsToTop() {
        val stack = stackOf(Destination.Home)
        AppNavigator(stack).push(Destination.DrinkLibrary())
        assertEquals(listOf<NavKey>(Destination.Home, Destination.DrinkLibrary()), stack.toList())
    }

    @Test
    fun pushIgnoresDestinationEqualToTopmost() {
        val stack = stackOf(Destination.Home)
        val navigator = AppNavigator(stack)
        navigator.push(Destination.DrinkLibrary())
        navigator.push(Destination.DrinkLibrary())
        assertEquals(listOf<NavKey>(Destination.Home, Destination.DrinkLibrary()), stack.toList())
    }

    @Test
    fun pushAllowsSameTypeWithDifferentArguments() {
        val stack = stackOf(Destination.Home, Destination.DrinkLibrary())
        AppNavigator(stack).push(Destination.DrinkLibrary(Category.SPIRITS))
        assertEquals(
            listOf<NavKey>(
                Destination.Home,
                Destination.DrinkLibrary(),
                Destination.DrinkLibrary(Category.SPIRITS),
            ),
            stack.toList()
        )
    }

    @Test
    fun popRemovesTopmost() {
        val stack = stackOf(Destination.Home, Destination.Settings)
        AppNavigator(stack).pop()
        assertEquals(listOf<NavKey>(Destination.Home), stack.toList())
    }

    @Test
    fun popIsNoOpAtRoot() {
        val stack = stackOf(Destination.Home)
        AppNavigator(stack).pop()
        assertEquals(listOf<NavKey>(Destination.Home), stack.toList())
    }

    @Test
    fun popCountRemovesSeveral() {
        val stack = stackOf(Destination.Home, Destination.DrinkLibrary(), Destination.Settings)
        AppNavigator(stack).pop(2)
        assertEquals(listOf<NavKey>(Destination.Home), stack.toList())
    }

    @Test
    fun popCountStopsAtRoot() {
        val stack = stackOf(Destination.Home, Destination.Settings)
        AppNavigator(stack).pop(5)
        assertEquals(listOf<NavKey>(Destination.Home), stack.toList())
    }

    @Test
    fun replaceSwapsTopmost() {
        val stack = stackOf(Destination.Home, Destination.Settings)
        AppNavigator(stack).replace(Destination.About)
        assertEquals(listOf<NavKey>(Destination.Home, Destination.About), stack.toList())
    }

    @Test
    fun switchToResetsStackToRoot() {
        val stack = stackOf(Destination.Home, Destination.DrinkLibrary(), Destination.Settings)
        AppNavigator(stack).switchTo(Destination.History())
        assertEquals(listOf<NavKey>(Destination.History()), stack.toList())
    }
}
