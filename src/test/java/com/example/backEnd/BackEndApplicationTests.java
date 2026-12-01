package com.example.backEnd;

import com.example.backEnd.model.Pedido;
import com.example.backEnd.model.Producto;
import com.example.backEnd.model.Cupon;
import com.example.backEnd.model.Usuario;
import com.example.backEnd.repository.CuponRepository;
import com.example.backEnd.repository.PedidoRepository;
import com.example.backEnd.repository.ProductoRepository;
import com.example.backEnd.repository.UsuarioRepository;
import com.example.backEnd.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BackEndApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PedidoRepository pedidoRepository;

	@Autowired
	private ProductoRepository productoRepository;

	@Autowired
	private CuponRepository cuponRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtService jwtService;

	private final List<String> testUsers = new ArrayList<>();
	private final List<Long> testProducts = new ArrayList<>();
	private final List<Long> testCoupons = new ArrayList<>();

	@AfterEach
	void cleanUp() {
		testUsers.forEach(username -> {
			pedidoRepository.findByUsuarioIgnoreCaseOrderByIdDesc(username).forEach(pedidoRepository::delete);
			usuarioRepository.findByUsername(username).ifPresent(usuarioRepository::delete);
		});
		testProducts.forEach(productoRepository::deleteById);
		testCoupons.forEach(cuponRepository::deleteById);
		testUsers.clear();
		testProducts.clear();
		testCoupons.clear();
	}

	@Test
	void contextLoads() {
	}

	@Test
	void registrationAlwaysCreatesAClientWithAnEncodedPassword() throws Exception {
		String username = createUserName();
		testUsers.add(username);
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"username\":\"" + username
								+ "\",\"password\":\"password-segura\",\"rol\":\"ADMIN\"}"))
				.andExpect(status().isCreated());

		Usuario registered = usuarioRepository.findByUsername(username).orElseThrow();
		assertEquals("CLIENTE", registered.getRol());
		assertTrue(passwordEncoder.matches("password-segura", registered.getPassword()));
	}

	@Test
	void adminJwtRetainsAdminAuthorityAndMalformedTokenIsRejected() throws Exception {
		mockMvc.perform(get("/api/pedidos")
						.header("Authorization", "Bearer " + jwtService.generateToken("admin")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/pedidos")
						.header("Authorization", "Bearer not-a-jwt"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void aClientCannotReadAnotherUsersOrders() throws Exception {
		String username = createUserName();
		createUser(username, "CLIENTE");

		mockMvc.perform(get("/api/pedidos/usuario/admin")
						.header("Authorization", "Bearer " + jwtService.generateToken(username)))
				.andExpect(status().isForbidden());
	}

	@Test
	void authenticatedUserCanReadAndUpdateTheirOwnProfile() throws Exception {
		String username = createUserName();
		Usuario usuario = createUser(username, "CLIENTE");
		usuario.setNombre("Nombre inicial");
		usuario.setApellido("Apellido inicial");
		usuario.setEmail("inicial@example.com");
		usuarioRepository.save(usuario);
		String token = "Bearer " + jwtService.generateToken(username);

		mockMvc.perform(get("/api/auth/me").header("Authorization", token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value(username))
				.andExpect(jsonPath("$.rol").value("CLIENTE"))
				.andExpect(jsonPath("$.email").value("inicial@example.com"))
				.andExpect(jsonPath("$.password").doesNotExist());

		mockMvc.perform(put("/api/auth/me")
						.header("Authorization", token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Ana\",\"apellido\":\"Manga\",\"email\":\"ana@example.com\",\"fecha\":\"2000-01-02\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("Ana"))
				.andExpect(jsonPath("$.apellido").value("Manga"))
				.andExpect(jsonPath("$.fecha").value("2000-01-02"));

		Usuario actualizado = usuarioRepository.findByUsername(username).orElseThrow();
		assertEquals("ana@example.com", actualizado.getEmail());
		assertEquals("2000-01-02", actualizado.getFecha().toString());
	}

	@Test
	void profileAndPasswordEndpointsRequireAuthentication() throws Exception {
		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(put("/api/auth/change-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"currentPassword\":\"password-segura\",\"newPassword\":\"nueva-clave-segura\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void aValidSessionCanRenewItsJwt() throws Exception {
		String username = createUserName();
		createUser(username, "CLIENTE");

		mockMvc.perform(post("/api/auth/refresh")
						.header("Authorization", "Bearer " + jwtService.generateToken(username)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token").isNotEmpty());
	}

	@Test
	void couponCrudIsAdminOnlyAndValidationCalculatesServerDiscount() throws Exception {
		String username = createUserName();
		createUser(username, "CLIENTE");
		String adminToken = "Bearer " + jwtService.generateToken("admin");
		String code = ("TEST" + UUID.randomUUID()).substring(0, 20).toUpperCase();
		String today = LocalDate.now().toString();
		String request = "{\"codigo\":\"" + code
				+ "\",\"descuento\":\"20% de rebaja\",\"inicio\":\"" + today
				+ "\",\"vencimiento\":\"" + today + "\",\"estado\":\"Activo\"}";

		mockMvc.perform(post("/api/cupones")
						.header("Authorization", "Bearer " + jwtService.generateToken(username))
						.contentType(MediaType.APPLICATION_JSON)
						.content(request))
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/cupones")
						.header("Authorization", adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(request))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.codigo").value(code));
		testCoupons.add(cuponRepository.findByCodigoIgnoreCase(code).orElseThrow().getId());

		mockMvc.perform(post("/api/cupones/validar")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"codigo\":\"" + code + "\",\"subtotal\":1250}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tipo").value("porcentaje"))
				.andExpect(jsonPath("$.descuento").value(250));

		mockMvc.perform(post("/api/cupones/validar")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"codigo\":\"" + code + "\",\"subtotal\":-1}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void orderAppliesCouponOnTheServerAndInvalidCouponDoesNotConsumeStock() throws Exception {
		String username = createUserName();
		createUser(username, "CLIENTE");
		Producto producto = new Producto();
		producto.setTitulo("Producto con cupón");
		producto.setNombre("Producto con cupón");
		producto.setPrecio(1250.0);
		producto.setStock(2);
		producto = productoRepository.save(producto);
		testProducts.add(producto.getId());

		Cupon cupon = new Cupon();
		cupon.setCodigo(("ORDER" + UUID.randomUUID()).substring(0, 20).toUpperCase());
		cupon.setDescuento("20%");
		cupon.setInicio(LocalDate.now());
		cupon.setVencimiento(LocalDate.now());
		cupon.setEstado("Activo");
		cupon = cuponRepository.save(cupon);
		testCoupons.add(cupon.getId());

		String token = "Bearer " + jwtService.generateToken(username);
		String payload = orderJson(producto.getId(), 1, 1250.0, username)
				.replace("\"productos\":", "\"codigoCupon\":\"" + cupon.getCodigo() + "\",\"productos\":");
		mockMvc.perform(post("/api/pedidos")
						.header("Authorization", token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.descuento").value(250))
				.andExpect(jsonPath("$.codigoCupon").value(cupon.getCodigo()))
				.andExpect(jsonPath("$.total").value(4000));
		assertEquals(1, productoRepository.findById(producto.getId()).orElseThrow().getStock());

		String invalidPayload = orderJson(producto.getId(), 1, 1250.0, username)
				.replace("\"productos\":", "\"codigoCupon\":\"NO-EXISTE\",\"productos\":");
		mockMvc.perform(post("/api/pedidos")
						.header("Authorization", token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(invalidPayload))
				.andExpect(status().isBadRequest());
		assertEquals(1, productoRepository.findById(producto.getId()).orElseThrow().getStock());
	}

	@Test
	void adminUserListingNeverExposesPasswordsAndClientCannotAccessIt() throws Exception {
		String username = createUserName();
		createUser(username, "CLIENTE");
		mockMvc.perform(get("/api/usuarios")
						.header("Authorization", "Bearer " + jwtService.generateToken(username)))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/usuarios")
						.header("Authorization", "Bearer " + jwtService.generateToken("admin")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].password").doesNotExist());
	}

	@Test
	void authenticatedUserCanChangePasswordOnlyAfterVerifyingCurrentPassword() throws Exception {
		String username = createUserName();
		Usuario usuario = createUser(username, "CLIENTE");
		String token = "Bearer " + jwtService.generateToken(username);

		mockMvc.perform(put("/api/auth/change-password")
						.header("Authorization", token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"currentPassword\":\"incorrecta\",\"newPassword\":\"nueva-clave-segura\"}"))
				.andExpect(status().isBadRequest());
		assertTrue(passwordEncoder.matches("password-segura", usuarioRepository
				.findByUsername(username).orElseThrow().getPassword()));

		mockMvc.perform(put("/api/auth/change-password")
						.header("Authorization", token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"currentPassword\":\"password-segura\",\"newPassword\":\"nueva-clave-segura\"}"))
				.andExpect(status().isOk());
		assertTrue(passwordEncoder.matches("nueva-clave-segura", usuarioRepository
				.findByUsername(username).orElseThrow().getPassword()));
	}

	@Test
	void orderUsesDatabasePriceAndCannotOversellOrAcceptNegativeQuantity() throws Exception {
		String username = createUserName();
		createUser(username, "CLIENTE");
		Producto producto = new Producto();
		producto.setTitulo("Producto de prueba");
		producto.setNombre("Producto de prueba");
		producto.setPrecio(1250.0);
		producto.setStock(2);
		producto = productoRepository.save(producto);
		testProducts.add(producto.getId());

		String token = "Bearer " + jwtService.generateToken(username);
		mockMvc.perform(post("/api/pedidos")
						.header("Authorization", token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(orderJson(producto.getId(), 1, 0.0, username)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.usuario").value(username))
				.andExpect(jsonPath("$.subtotal").value(1250.0))
				.andExpect(jsonPath("$.total").value(4250.0))
				.andExpect(jsonPath("$.estado").value("Pendiente"));
		assertEquals(1, productoRepository.findById(producto.getId()).orElseThrow().getStock());

		mockMvc.perform(post("/api/pedidos")
						.header("Authorization", token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(orderJson(producto.getId(), -1, 1250.0, username)))
				.andExpect(status().isBadRequest());
		assertEquals(1, productoRepository.findById(producto.getId()).orElseThrow().getStock());

		mockMvc.perform(post("/api/pedidos")
						.header("Authorization", token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(orderJson(producto.getId(), 2, 1250.0, username)))
				.andExpect(status().isUnprocessableEntity());
		assertEquals(1, productoRepository.findById(producto.getId()).orElseThrow().getStock());

		mockMvc.perform(post("/api/pedidos")
						.contentType(MediaType.APPLICATION_JSON)
						.content(orderJson(producto.getId(), 1, 1250.0, username)))
				.andExpect(status().isUnauthorized());
		assertEquals(1, productoRepository.findById(producto.getId()).orElseThrow().getStock());

		Pedido pedido = pedidoRepository.findByUsuarioIgnoreCaseOrderByIdDesc(username).get(0);
		String adminToken = "Bearer " + jwtService.generateToken("admin");
		Long userId = usuarioRepository.findByUsername(username).orElseThrow().getId();
		mockMvc.perform(delete("/api/usuarios/" + userId)
						.header("Authorization", adminToken))
				.andExpect(status().isConflict());

		mockMvc.perform(delete("/api/productos/" + producto.getId())
						.header("Authorization", adminToken))
				.andExpect(status().isConflict());

		mockMvc.perform(put("/api/pedidos/" + pedido.getId() + "/estado")
						.header("Authorization", adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"estado\":\"Cancelado\"}"))
				.andExpect(status().isOk());
		assertEquals(2, productoRepository.findById(producto.getId()).orElseThrow().getStock());

		mockMvc.perform(put("/api/pedidos/" + pedido.getId() + "/estado")
						.header("Authorization", adminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"estado\":\"Cancelado\"}"))
				.andExpect(status().isOk());
		assertEquals(2, productoRepository.findById(producto.getId()).orElseThrow().getStock());
	}

	private String createUserName() {
		return "test-" + UUID.randomUUID();
	}

	private Usuario createUser(String username, String role) {
		Usuario usuario = new Usuario();
		usuario.setUsername(username);
		usuario.setPassword(passwordEncoder.encode("password-segura"));
		usuario.setRol(role);
		usuario = usuarioRepository.save(usuario);
		testUsers.add(username);
		return usuario;
	}

	private String orderJson(Long productId, int quantity, double price, String username) {
		return "{\"usuario\":\"" + username
				+ "\",\"subtotal\":" + price
				+ ",\"total\":" + price
				+ ",\"direccion\":\"Calle de prueba 123\""
				+ ",\"region\":\"metropolitana\""
				+ ",\"telefono\":\"912345678\""
				+ ",\"rut\":\"12345678-5\""
				+ ",\"productos\":[{\"producto\":{\"id\":" + productId
				+ "},\"cantidad\":" + quantity + ",\"precio\":" + price + "}]}";
	}
}
