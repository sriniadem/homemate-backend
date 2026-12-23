package com.homemate.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * The ErrorCode enum must match the approved contract (docs/05-api/openapi.yaml, components.schemas.ErrorCode).
 */
class ErrorCodeContractTest {

	@Test
	@SuppressWarnings("unchecked")
	void enumMatchesTheApprovedContract() throws IOException {
		LoaderOptions options = new LoaderOptions();
		options.setCodePointLimit(20 * 1024 * 1024);
		Map<String, Object> spec;
		try (Reader reader = Files.newBufferedReader(Path.of("docs/05-api/openapi.yaml"))) {
			spec = new Yaml(new SafeConstructor(options)).load(reader);
		}
		Map<String, Object> schemas = (Map<String, Object>) ((Map<String, Object>) spec.get("components"))
			.get("schemas");
		List<String> contract = (List<String>) ((Map<String, Object>) schemas.get("ErrorCode")).get("enum");

		List<String> implemented = Arrays.stream(ErrorCode.values()).map(Enum::name).toList();
		assertThat(implemented).containsExactlyInAnyOrderElementsOf(contract);
	}

	@Test
	void statusesStayWithinTheApprovedSet() {
		List<Integer> approved = List.of(400, 401, 403, 404, 409, 413, 429, 500);
		for (ErrorCode code : ErrorCode.values()) {
			assertThat(approved).as(code.name()).contains(code.status().value());
		}
	}
}
