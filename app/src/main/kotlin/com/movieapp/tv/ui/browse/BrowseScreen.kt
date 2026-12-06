package com.movieapp.tv.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.tv.material3.Text
import com.movieapp.tv.LocalAppContainer
import com.movieapp.tv.domain.Category
import com.movieapp.tv.ui.common.rememberFocusMemory
import com.movieapp.tv.ui.common.rememberQuery
import com.movieapp.tv.ui.common.requestFocusIfAttached
import com.movieapp.tv.ui.components.MovieGrid
import com.movieapp.tv.ui.components.RailState
import com.movieapp.tv.ui.components.rememberCardActions
import com.movieapp.tv.ui.filter.FilterOption
import com.movieapp.tv.ui.filter.FilterSelect
import com.movieapp.tv.ui.theme.Muted
import java.util.Calendar

private const val BROWSE_COLUMNS = 7
private const val DEFAULT_SORT = "modified.time"

private val SORT_OPTIONS = listOf(
  FilterOption("Mới cập nhật", DEFAULT_SORT),
  FilterOption("Ngày đăng", "_id"),
  FilterOption("Năm sản xuất", "year"),
  FilterOption("IMDB", "tmdb.vote_average"),
)

private val ALL = FilterOption("Tất cả", "")

private fun yearOptions(): List<FilterOption> {
  val currentYear = Calendar.getInstance().get(Calendar.YEAR)
  return listOf(ALL) + (0 until 30).map { (currentYear - it).toString().let { year -> FilterOption(year, year) } }
}

private fun List<Category>?.asOptions() = listOf(ALL) + orEmpty().map { FilterOption(it.name, it.slug) }

/** Where focus lands when the page opens with nothing remembered. */
enum class BrowseFocus { FILTERS, GRID }

/**
 * One catalogue list with a row of filter chips above a poster grid. The chips become query
 * parameters of the list endpoint; KKPhim honours them, while VSMov answers the unfiltered list.
 * With [titleFromSource] the heading is the list title the source answers with, and [title]
 * stands in while it is missing or empty.
 */
@Composable
fun BrowseScreen(
  slug: String,
  title: String,
  navigate: (NavKey) -> Unit,
  firstFocus: BrowseFocus,
  titleFromSource: Boolean,
  rail: RailState? = null,
) {
  val container = LocalAppContainer.current
  val lead by container.session.preferredSource.collectAsState()

  var category by rememberSaveable { mutableStateOf("") }
  var country by rememberSaveable { mutableStateOf("") }
  var year by rememberSaveable { mutableStateOf("") }
  var sortField by rememberSaveable { mutableStateOf(DEFAULT_SORT) }

  val params = buildMap {
    // KKPhim and VSMov answer the default sort without the parameter, and leaving it out shares the cache entry of Home's rows for this list.
    if (sortField != DEFAULT_SORT) put("sort_field", sortField)
    if (category.isNotEmpty()) put("category", category)
    if (country.isNotEmpty()) put("country", country)
    if (year.isNotEmpty()) put("year", year)
  }
  val query = rememberQuery(container.movies.list(slug, lead, params))
  val categories = rememberQuery(container.movies.genres(lead))
  val countries = rememberQuery(container.movies.countries(lead))
  val categoryOptions = categories.data.asOptions()
  val countryOptions = countries.data.asOptions()
  val years = remember { yearOptions() }
  val firstChip = remember { FocusRequester() }
  val focusMemory = rememberFocusMemory(resetKey = lead)

  val heading = if (titleFromSource) query.data?.title?.ifEmpty { null } ?: title else title
  val summary = listOfNotNull(
    categoryOptions.labelOf(category),
    countryOptions.labelOf(country),
    year.ifEmpty { null },
    query.data?.pagination?.totalItems?.takeIf { it > 0 }?.let { "$it phim" },
  ).joinToString(" · ")

  Column(Modifier.fillMaxSize().padding(top = 20.dp)) {
    Row(Modifier.padding(horizontal = 28.dp).padding(bottom = 14.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(heading, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
      if (summary.isNotEmpty()) Text(summary, fontSize = 12.sp, color = Muted, modifier = Modifier.padding(bottom = 3.dp))
    }
    Row(Modifier.padding(horizontal = 28.dp).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilterSelect("Thể loại", category, categoryOptions, { category = it }, Modifier.focusRequester(firstChip))
      FilterSelect("Quốc gia", country, countryOptions, { country = it })
      FilterSelect("Năm", year, years, { year = it })
      FilterSelect("Sắp xếp", sortField, SORT_OPTIONS, { sortField = it }, defaultValue = DEFAULT_SORT)
    }
    MovieGrid(
      items = query.data?.items.orEmpty(),
      isLoading = query.isLoading,
      isError = query.isError,
      onRetry = query.retry,
      actions = rememberCardActions(navigate),
      focusMemory = focusMemory,
      columns = BROWSE_COLUMNS,
      // A source switch from the rail reloads the grid; its first card must not take focus from the rail.
      takeInitialFocus = { firstFocus == BrowseFocus.GRID && rail?.isInUse != true },
    )
  }
  LaunchedEffect(Unit) { if (firstFocus == BrowseFocus.FILTERS && focusMemory.current == null) firstChip.requestFocusIfAttached() }
}

private fun List<FilterOption>.labelOf(value: String): String? = if (value.isEmpty()) null else firstOrNull { it.value == value }?.label
