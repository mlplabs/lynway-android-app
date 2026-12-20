package org.lynway.wms.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class ApiResponse<T>(
    val data: T
)

// --- System & Auth ---

@Serializable
data class SystemInfoDto(
    val version: String = "",
    @SerialName("auth_mode") val authMode: String = "none",
    @SerialName("require_password") val requirePassword: Boolean = false,
    @SerialName("instance_name") val instanceName: String = "",
    val audience: String = "",
    @SerialName("carry_enabled") val carryEnabled: Boolean = false,
    @SerialName("connect_uri") val connectUri: String = "",
    @SerialName("default_lang") val defaultLang: String = "",
    @SerialName("default_theme") val defaultTheme: String = ""
)

@Serializable
data class LoginRequestDto(
    val login: String,
    val password: String? = null
)

@Serializable
data class LoginResponseDto(
    val token: String,
    @SerialName("user_name") val userName: String = ""
)

// --- Topology ---

@Serializable
data class WarehouseDto(
    val id: Int,
    val name: String
)

@Serializable
data class ZoneDto(
    val id: Int,
    val name: String,
    val type: String,
    @SerialName("is_system") val isSystem: Boolean = false,
    @SerialName("warehouse_id") val warehouseId: Int,
    @SerialName("has_cells") val hasCells: Boolean = false,
    @SerialName("allow_carry") val allowCarry: Boolean = false
)

@Serializable
data class CellDto(
    val id: Int,
    val name: String,
    @SerialName("whs_id") val whsId: Int = 0,
    @SerialName("zone_id") val zoneId: Int = 0,
    @SerialName("not_allowed_in") val notAllowedIn: Boolean = false,
    @SerialName("not_allowed_out") val notAllowedOut: Boolean = false
)

// --- Catalog & Details ---

@Serializable
data class ItemSuggestDto(
    val id: Int,
    val name: String,
    @SerialName("manufacturer_id") val manufacturerId: Int? = null,
    @SerialName("manufacturer_name") val manufacturerName: String? = null,
    val sku: String? = null,
    val barcode: String? = null,
    val tags: List<String> = emptyList()
)

@Serializable
data class ItemStockLocationDto(
    @SerialName("whs_id") val whsId: Int = 0,
    @SerialName("whs_name") val whsName: String = "",
    @SerialName("zone_id") val zoneId: Int = 0,
    @SerialName("zone_name") val zoneName: String = "",
    @SerialName("zone_type") val zoneType: String = "",
    @SerialName("cell_id") val cellId: Int? = null,
    @SerialName("cell_name") val cellName: String? = null,
    @SerialName("container_id") val containerId: Int? = null,
    @SerialName("container_name") val containerName: String? = null,
    val quantity: Int = 0
)

@Serializable
data class ItemDetailsDto(
    val id: Int,
    val name: String,
    @SerialName("manufacturer_id") val manufacturerId: Int? = null,
    @SerialName("manufacturer_name") val manufacturerName: String? = null,
    val sku: String? = null,
    val barcode: String? = null,
    val tags: List<String> = emptyList(),
    @SerialName("total_available") val totalAvailable: Int = 0,
    val locations: List<ItemStockLocationDto> = emptyList(),
    val images: List<ItemImageDto> = emptyList()
)

@Serializable
data class StockItemEntryDto(
    @SerialName("item_id") val itemId: Int,
    val name: String = "",
    @SerialName("manufacturer_name") val manufacturerName: String? = null,
    val sku: String? = null,
    val barcode: String? = null,
    val quantity: Int = 0
)

@Serializable
data class NestedContainerEntryDto(
    val id: Int,
    val name: String = "",
    val type: Int = 0,
    val depth: Int = 0,
    @SerialName("items_count") val itemsCount: Int = 0,
    @SerialName("child_containers_count") val childContainersCount: Int = 0
)

@Serializable
data class ContainerLocationInfoDto(
    @SerialName("whs_id") val whsId: Int = 0,
    @SerialName("whs_name") val whsName: String = "",
    @SerialName("zone_id") val zoneId: Int = 0,
    @SerialName("zone_name") val zoneName: String = "",
    @SerialName("zone_type") val zoneType: String = "",
    @SerialName("cell_id") val cellId: Int? = null,
    @SerialName("cell_name") val cellName: String? = null,
    @SerialName("parent_id") val parentId: Int = 0,
    @SerialName("parent_name") val parentName: String? = null
)

@Serializable
data class ContainerDetailsDto(
    val id: Int,
    val name: String = "",
    val type: Int = 0,
    @SerialName("parent_id") val parentId: Int = 0,
    @SerialName("root_id") val rootId: Int = 0,
    val depth: Int = 0,
    val location: ContainerLocationInfoDto? = null,
    val containers: List<NestedContainerEntryDto> = emptyList(),
    val items: List<StockItemEntryDto> = emptyList()
)

@Serializable
data class CellDetailsDto(
    val id: Int,
    val name: String = "",
    @SerialName("whs_id") val whsId: Int = 0,
    @SerialName("whs_name") val whsName: String = "",
    @SerialName("zone_id") val zoneId: Int = 0,
    @SerialName("zone_name") val zoneName: String = "",
    @SerialName("zone_type") val zoneType: String = "",
    @SerialName("not_allowed_in") val notAllowedIn: Boolean = false,
    @SerialName("not_allowed_out") val notAllowedOut: Boolean = false,
    @SerialName("is_service") val isService: Boolean = false,
    val containers: List<NestedContainerEntryDto> = emptyList(),
    val items: List<StockItemEntryDto> = emptyList()
)

@Serializable
data class ScanResponseDto(
    val type: String = "",
    val item: ItemDetailsDto? = null,
    val items: List<ItemDetailsDto> = emptyList(),
    val container: ContainerDetailsDto? = null,
    val cell: CellDetailsDto? = null
)

// --- FCC & Containers ---

@Serializable
data class ResolveItemResponseDto(
    val item: ItemSuggestDto,
    val action: String = ""
)

@Serializable
data class CreateContainerRequestDto(
    val name: String = ""
)

@Serializable
data class CreateContainerResponseDto(
    val id: Int,
    val name: String = "",
    val type: Int = 0,
    @SerialName("parent_id") val parentId: Int = 0,
    @SerialName("root_id") val rootId: Int = 0,
    val depth: Int = 0,
    @SerialName("qr_code") val qrCode: String = ""
)

// --- Storage Operations ---

@Serializable
data class LocationDto(
    @SerialName("whs_id") val whsId: Int,
    @SerialName("zone_id") val zoneId: Int,
    @SerialName("cell_id") val cellId: Int? = null,
    @SerialName("container_id") val containerId: Int? = null
)

@Serializable
data class ReceiveItemRequestDto(
    @SerialName("item_id") val itemId: Int,
    val quantity: Int,
    val to: LocationDto
)

@Serializable
data class MoveItemRequestDto(
    @SerialName("item_id") val itemId: Int,
    val quantity: Int,
    val from: LocationDto,
    val to: LocationDto
)

@Serializable
data class DispatchItemRequestDto(
    @SerialName("item_id") val itemId: Int,
    val quantity: Int,
    val from: LocationDto
)

@Serializable
data class PlaceContainerRequestDto(
    @SerialName("container_id") val containerId: Int,
    val to: LocationDto
)

@Serializable
data class MoveContainerRequestDto(
    @SerialName("container_id") val containerId: Int,
    val from: LocationDto,
    val to: LocationDto
)

@Serializable
data class NestContainerRequestDto(
    @SerialName("child_id") val childId: Int,
    @SerialName("target_parent_id") val targetParentId: Int
)

@Serializable
data class UnnestContainerRequestDto(
    @SerialName("container_id") val containerId: Int,
    val to: LocationDto
)

@Serializable
data class DispatchContainerRequestDto(
    @SerialName("container_id") val containerId: Int,
    val from: LocationDto
)


@Serializable
data class ResolveItemRequestDto(
    @SerialName("base_id") val baseId: Int? = null,
    val name: String,
    @SerialName("manufacturer_id") val manufacturerId: Int? = null,
    val sku: String? = null,
    val barcode: String? = null,
    val tags: List<String> = emptyList()
)

@Serializable
data class ManufacturerDto(
    val id: Int,
    val name: String
)

@Serializable
data class ResolveManufacturerRequestDto(
    @SerialName("base_id") val baseId: Int? = null,
    val name: String
)

@Serializable
data class ResolveManufacturerResponseDto(
    val manufacturer: ManufacturerDto,
    val action: String = ""
)

@Serializable
data class UpdateItemRequestDto(
    val name: String,
    @SerialName("manufacturer_id") val manufacturerId: Int? = null,
    val sku: String? = null,
    val barcode: String? = null,
    val tags: List<String> = emptyList()
)

@Serializable
data class ItemImageDto(
    val id: Int,
    val url: String,
    @SerialName("sort_order") val sortOrder: Int = 0
)

interface WmsApi {

    @GET("api/v1/system/info")
    suspend fun getSystemInfo(): ApiResponse<SystemInfoDto>

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequestDto): ApiResponse<LoginResponseDto>

    @GET("api/v1/warehouses")
    suspend fun listWarehouses(): ApiResponse<List<WarehouseDto>>

    @GET("api/v1/zones")
    suspend fun listZones(@Query("warehouse_id") warehouseId: Int): ApiResponse<List<ZoneDto>>

    @GET("api/v1/cells")
    suspend fun listCells(@Query("zone_id") zoneId: Int): ApiResponse<List<CellDto>>

    @GET("api/v1/items/suggest")
    suspend fun suggestItems(
        @Query("q") query: String,
        @Query("l") limit: Int = 15
    ): ApiResponse<List<ItemSuggestDto>>

    @GET("api/v1/scan")
    suspend fun scanCode(@Query("code") code: String): ApiResponse<ScanResponseDto>

    @GET("api/v1/items/{id}/details")
    suspend fun getItemDetails(@Path("id") id: Int): ApiResponse<ItemDetailsDto>

    @POST("api/v1/items/resolve")
    suspend fun resolveItem(@Body body: ResolveItemRequestDto): ApiResponse<ResolveItemResponseDto>

    @POST("api/v1/containers")
    suspend fun createContainer(@Body body: CreateContainerRequestDto): ApiResponse<CreateContainerResponseDto>

    @GET("api/v1/containers/{id}")
    suspend fun getContainerById(@Path("id") id: Int): ApiResponse<ContainerDetailsDto>

    @GET("api/v1/cells/{id}")
    suspend fun getCellById(@Path("id") id: Int): ApiResponse<CellDetailsDto>

    @POST("api/v1/storage/items/receive")
    suspend fun receiveItem(
        @Header("Idempotency-Key") key: String,
        @Body body: ReceiveItemRequestDto
    ): ApiResponse<JsonElement>

    @POST("api/v1/storage/items/move")
    suspend fun moveItem(
        @Header("Idempotency-Key") key: String,
        @Body body: MoveItemRequestDto
    ): ApiResponse<JsonElement>

    @POST("api/v1/storage/items/dispatch")
    suspend fun dispatchItem(
        @Header("Idempotency-Key") key: String,
        @Body body: DispatchItemRequestDto
    ): ApiResponse<JsonElement>

    @POST("api/v1/storage/containers/place")
    suspend fun placeContainer(
        @Header("Idempotency-Key") key: String,
        @Body body: PlaceContainerRequestDto
    ): ApiResponse<JsonElement>

    @POST("api/v1/storage/containers/move")
    suspend fun moveContainer(
        @Header("Idempotency-Key") key: String,
        @Body body: MoveContainerRequestDto
    ): ApiResponse<JsonElement>

    @POST("api/v1/storage/containers/nest")
    suspend fun nestContainer(
        @Header("Idempotency-Key") key: String,
        @Body body: NestContainerRequestDto
    ): ApiResponse<JsonElement>

    @POST("api/v1/storage/containers/unnest")
    suspend fun unnestContainer(
        @Header("Idempotency-Key") key: String,
        @Body body: UnnestContainerRequestDto
    ): ApiResponse<JsonElement>

    @POST("api/v1/storage/containers/dispatch")
    suspend fun dispatchContainer(
        @Header("Idempotency-Key") key: String,
        @Body body: DispatchContainerRequestDto
    ): ApiResponse<JsonElement>

    @GET("api/v1/manufacturers/suggest")
    suspend fun suggestManufacturers(
        @Query("q") query: String,
        @Query("l") limit: Int = 10
    ): ApiResponse<List<ManufacturerDto>>

    @POST("api/v1/manufacturers/resolve")
    suspend fun resolveManufacturer(@Body body: ResolveManufacturerRequestDto): ApiResponse<ResolveManufacturerResponseDto>

    @retrofit2.http.PATCH("api/v1/items/{id}")
    suspend fun updateItem(
        @Path("id") id: Int,
        @Body body: UpdateItemRequestDto
    ): ApiResponse<ItemSuggestDto>

    @retrofit2.http.Multipart
    @POST("api/v1/items/{id}/images")
    suspend fun uploadItemImage(
        @Path("id") id: Int,
        @retrofit2.http.Part file: okhttp3.MultipartBody.Part
    ): ApiResponse<ItemImageDto>

    @retrofit2.http.DELETE("api/v1/items/{id}/images/{imageId}")
    suspend fun deleteItemImage(
        @Path("id") id: Int,
        @Path("imageId") imageId: Int
    ): retrofit2.Response<Unit>

    @GET("api/v1/items/tags/suggest")
    suspend fun suggestTags(
        @Query("q") query: String = "",
        @Query("l") limit: Int = 15
    ): ApiResponse<List<String>>
}