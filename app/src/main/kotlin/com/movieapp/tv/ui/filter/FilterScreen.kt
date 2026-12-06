package com.movieapp.tv.ui.filter

import com.movieapp.tv.ui.common.requestFocusIfAttached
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
import com.movieapp.tv.ui.components.rememberCardActions
import com.movieapp.tv.ui.common.rememberFocusMemory
import com.movieapp.tv.ui.common.rememberQuery
import com.movieapp.tv.ui.components.MovieGrid
import java.util.Calendar

private const val FILTER_LIST_SLUG = "phim-moi-cap-nhat"

private val SORT_OPTIONS = listOf(
  FilterOption("Mới cập nhật", "modified.time"),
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

@Composable
fun FilterScreen(navigate: (NavKey) -> Unit) {
  val container = LocalAppContainer.current
  val lead by container.session.preferredSource.collectAsState()

  var category by rememberSaveable { mutableStateOf("") }
  var country by rememberSaveable { mutableStateOf("") }
  var year by rememberSaveable { mutableStateOf("") }
  var sortField by rememberSaveable { mutableStateOf("modified.time") }

  val params = buildMap {
    put("sort_field", sortField)
    if (category.isNotEmpty()) put("category", category)
    if (country.isNotEmpty()) put("country", country)
    if (year.isNotEmpty()) put("year", year)
  }
  val query = rememberQuery(container.movies.list(FILTER_LIST_SLUG, lead, params))
  val categories = rememberQuery(container.movies.genres(lead))
  val countries = rememberQuery(container.movies.countries(lead))
  val years = remember { yearOptions() }
  val firstSelect = remember { FocusRequester() }
  val focusMemory = rememberFocusMemory()

  Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
    Text("Bộ Lọc", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp))
    Row(Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      FilterSelect("Thể loại", category, categories.data.asOptions(), { category = it }, Modifier.focusRequester(firstSelect))
      FilterSelect("Quốc gia", country, countries.data.asOptions(), { country = it })
      FilterSelect("Năm", year, years, { year = it })
      FilterSelect("Sắp xếp", sortField, SORT_OPTIONS, { sortField = it })
    }
    MovieGrid(
      items = query.data?.items.orEmpty(),
      isLoading = query.isLoading,
      isError = query.isError,
      onRetry = query.retry,
      actions = rememberCardActions(navigate),
      focusMemory = focusMemory,
      // The category picker holds the first focus here, as in the React Native build.
      takeInitialFocus = false,
    )
  }
  LaunchedEffect(Unit) { if (focusMemory.current == null) firstSelect.requestFocusIfAttached() }
}
