package mx.cucii.school.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.data.jdbc.autoconfigure.DataJdbcRepositoriesAutoConfiguration;

/**
 * La persistencia usa JdbcTemplate + RowMapper, no Spring Data JDBC.
 * Se excluye su auto-configuración para evitar que el arranque del contexto
 * exija una conexión a la BD (p. ej. en PlatformApplicationTests sin PostgreSQL).
 */
@SpringBootApplication(exclude = DataJdbcRepositoriesAutoConfiguration.class)
public class PlatformApplication {

	public static void main(String[] args) {
		SpringApplication.run(PlatformApplication.class, args);
	}

}
