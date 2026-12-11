package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Exports the exact runtime policy and tool schemas for a reproducible freeze, without provider access. */
@EnabledIfEnvironmentVariable(named="CHAT_AI_EXPORT_CONTRACTS",matches="true")
class AiV5ContractExportTest {
    @Test void exportRuntimeContracts() throws Exception {
        Path directory=Path.of("target/ai-first-contracts");Files.createDirectories(directory);
        Files.writeString(directory.resolve("policy.txt"),ChatPolicy.SYSTEM,StandardCharsets.UTF_8);
        var schemas=new TreeMap<String,Object>();
        AiSchemas.TOOLS.forEach((name,type)->schemas.put(name,AiSchemas.schema(type)));
        new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(directory.resolve("tools.json").toFile(),schemas);
        new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(directory.resolve("generation-config.json").toFile(),ChatProviderConfiguration.generationProfile(System.getenv()::get));
        new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(directory.resolve("identity.json").toFile(),ChatProviderConfiguration.configuredIdentity(System.getenv()::get));
    }
}
