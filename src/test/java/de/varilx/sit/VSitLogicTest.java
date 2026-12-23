package de.varilx.sit;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VSitLogicTest {

    @Test
    void emptyOrBlankMessagesAreSuppressed() {
        assertFalse(VSit.shouldSendMessage(""));
        assertFalse(VSit.shouldSendMessage("   "));
        assertFalse(VSit.shouldSendMessage("\t\n"));
        assertTrue(VSit.shouldSendMessage("<prefix>You are now sitting down"));
        assertTrue(VSit.shouldSendMessage(null));
    }

    @Test
    void armorStandOffsetsMatchBlockTypes() {
        assertEquals(0.2, VSit.computeArmorStandOffset(Material.STONE, null, true), 1e-6);
        assertEquals(-0.72, VSit.computeArmorStandOffset(Material.RED_CARPET, null, false), 1e-6);
        assertEquals(-0.72, VSit.computeArmorStandOffset(Material.MOSS_CARPET, null, false), 1e-6);
        assertEquals(-0.2, VSit.computeArmorStandOffset(Material.STONE, null, false), 1e-6);
    }

    @Test
    void miniMessageAndPlayerPlaceholderWorkAcrossAdventureVersions() {
        Component rendered = MiniMessage.miniMessage().deserialize(
                "<!i><gray><prefix><green>You are now sitting on <yellow>%player%</yellow></green>",
                Placeholder.parsed("prefix", "<b><gradient:#08FB22:#BBFDAD>[VSit]</gradient></b><reset><!i><gray> ")
        ).replaceText(
                TextReplacementConfig.builder()
                        .matchLiteral("%player%")
                        .replacement("Alice")
                        .build()
        );
        String plain = PlainTextComponentSerializer.plainText().serialize(rendered);
        assertEquals("[VSit] You are now sitting on Alice", plain);
    }
}
