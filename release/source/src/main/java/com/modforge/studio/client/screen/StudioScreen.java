package com.modforge.studio.client.screen;

import com.modforge.studio.ModForgeStudio;
import com.modforge.studio.build.GradleBuilder;
import com.modforge.studio.client.ClientStudio;
import com.modforge.studio.client.ui.PixelCanvas;
import com.modforge.studio.client.ui.StudioButton;
import com.modforge.studio.client.ui.Theme;
import com.modforge.studio.core.ItemDef;
import com.modforge.studio.core.Project;
import com.modforge.studio.core.StudioPaths;
import com.modforge.studio.core.TextureLayer;
import com.modforge.studio.core.TextureOps;
import com.modforge.studio.script.ScriptEngine;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The studio shell. Every control here edits the real project model and every action calls the same
 * code paths the commands and the exporter use; nothing is a mock-up.
 */
public class StudioScreen extends Screen {
    public enum Section {
        OVERVIEW("Overview"), ITEMS("Items"), TEXTURE("Texture"), CODE("Code"), BUILD("Build"),
        PROJECTS("Projects"), SETTINGS("Settings");

        final String label;

        Section(String label) {
            this.label = label;
        }
    }

    private static final int RAIL_W = 126;
    private static final int TOP_H = 34;
    private static final int ROW = 20;
    private static final int PAGE_SIZE = 11;

    private Section section;
    private boolean rebuildPending;
    private int page;

    // Items section
    private EditBox nameField;
    private EditBox idField;
    private EditBox stackField;
    private EditBox tooltipField;

    // Texture section
    private PixelCanvas canvas;
    private int selectedLayer;
    private int[] undoBuffer;
    private EditBox texturePath;
    private static final int[] PALETTE = {
            0xFF000000, 0xFFFFFFFF, 0xFF8A93A6, 0xFFE05252, 0xFFE8843B, 0xFFE8C547, 0xFF7ED957,
            0xFF3EC9B0, 0xFF4C8DFF, 0xFF8A6BFF, 0xFFE05CC4, 0xFF8B5A2B, 0xFF2B2F3A, 0xFFC7CEDB,
            0xFF5B1F18, 0xFF1F3B5B
    };
    private int paletteColor = 0xFFE05252;

    // Code section
    private MultiLineEditBox scriptEditor;
    private String scriptOutput = "";
    private String javaPreview = "";
    private int javaPreviewPage;

    // Build section
    private int logScroll;

    // Projects section
    private EditBox newProjectField;

    // Settings
    private StudioButton modeButton;

    public StudioScreen(Section section) {
        super(Component.literal("Mod Forge Studio"));
        this.section = section;
    }

    // ------------------------------------------------------------------ layout

    private int contentX() {
        return RAIL_W + 10;
    }

    private int contentY() {
        return TOP_H + 10;
    }

    private int contentW() {
        return width - contentX() - 10;
    }

    private int contentH() {
        return height - contentY() - 26;
    }

    @Override
    protected void init() {
        rebuild();
    }

    private void requestRebuild() {
        rebuildPending = true;
    }

    private void rebuild() {
        clearWidgets();
        labels.clear();
        canvas = null;
        nameField = idField = stackField = tooltipField = null;
        texturePath = newProjectField = null;
        scriptEditor = null;

        Project project = ClientStudio.project();

        // Left rail: section buttons.
        int y = TOP_H + 12;
        for (Section value : Section.values()) {
            StudioButton button = new StudioButton(8, y, RAIL_W - 16, ROW,
                    Component.literal(value.label), b -> {
                section = value;
                page = 0;
                requestRebuild();
            });
            button.selected(value == section);
            addRenderableWidget(button);
            y += ROW + 4;
        }
        addRenderableWidget(new StudioButton(8, height - 28, RAIL_W - 16, 20,
                Component.literal("Close (Esc)"), b -> onClose()));

        switch (section) {
            case OVERVIEW -> initOverview(project);
            case ITEMS -> initItems(project);
            case TEXTURE -> initTexture(project);
            case CODE -> initCode(project);
            case BUILD -> initBuild(project);
            case PROJECTS -> initProjects();
            case SETTINGS -> initSettings();
        }
    }

    // ------------------------------------------------------------------ overview

    private void initOverview(Project project) {
        int x = contentX() + 12;
        int y = contentY() + 26;
        int w = 150;
        int gap = 12;
        int fieldH = 18;

        label("Project name", x, y);
        nameField = field(x, y + 11, 220, project.getName(), value -> {
            project.setName(value);
            ClientStudio.markDirty();
        });
        label("Namespace (mod id)", x + 240, y);
        idField = field(x + 240, y + 11, 140, project.getNamespace(), value -> {
            project.setNamespace(value);
            ClientStudio.markDirty();
        });

        y += 44;
        label("Version", x, y);
        stackField = field(x, y + 11, 100, project.getVersion(), value -> {
            project.setVersion(value);
            ClientStudio.markDirty();
        });
        label("Author", x + 120, y);
        tooltipField = field(x + 120, y + 11, 160, project.getAuthor(), value -> {
            project.setAuthor(value);
            ClientStudio.markDirty();
        });

        y += 44;
        label("Description", x, y);
        EditBox description = field(x, y + 11, 380, project.getDescription(), value -> {
            project.setDescription(value);
            ClientStudio.markDirty();
        });
        description.setMaxLength(400);

        int buttonY = contentY() + contentH() - 66;
        addRenderableWidget(new StudioButton(x, buttonY, 118, 20, Component.literal("Save project"),
                b -> {
                    ClientStudio.save();
                    ClientStudio.setStatus("Saved '" + project.getName() + "'");
                }));
        addRenderableWidget(new StudioButton(x + 124, buttonY, 130, 20, Component.literal("Apply to world"),
                b -> {
                    String result = ClientStudio.applyToWorld();
                    ClientStudio.setStatus(result);
                    bump();
                }).accent(Theme.SUCCESS));
        addRenderableWidget(new StudioButton(x, buttonY + 24, 118, 20, Component.literal("Export mod"),
                b -> {
                    ClientStudio.setStatus(ClientStudio.exportProject());
                    section = Section.BUILD;
                    page = 0;
                    requestRebuild();
                }));
        addRenderableWidget(new StudioButton(x + 124, buttonY + 24, 130, 20, Component.literal("Open item editor"),
                b -> {
                    section = Section.ITEMS;
                    requestRebuild();
                }));
    }

    // ------------------------------------------------------------------ items

    private void initItems(Project project) {
        int listX = contentX() + 8;
        int listY = contentY() + 22;
        int listW = 176;
        List<ItemDef> items = project.getItems();
        int pages = Math.max(1, (items.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(0, Math.min(page, pages - 1));

        for (int i = 0; i < PAGE_SIZE; i++) {
            int index = page * PAGE_SIZE + i;
            if (index >= items.size()) {
                break;
            }
            ItemDef def = items.get(index);
            String text = String.format("%d  %s", index, def.getId());
            StudioButton row = new StudioButton(listX, listY + i * ROW, listW, ROW - 1,
                    Component.literal(text), b -> {
                ClientStudio.select(def);
                requestRebuild();
            });
            row.selected(def == ClientStudio.selected());
            addRenderableWidget(row);
        }

        int navY = listY + PAGE_SIZE * ROW + 2;
        addRenderableWidget(new StudioButton(listX, navY, 34, 18, Component.literal("<"),
                b -> {
                    page = Math.max(0, page - 1);
                    requestRebuild();
                }));
        addRenderableWidget(new StudioButton(listX + 38, navY, 34, 18, Component.literal(">"),
                b -> {
                    page = Math.min(pages - 1, page + 1);
                    requestRebuild();
                }));
        addRenderableWidget(new StudioButton(listX + 76, navY, listW - 76, 18,
                Component.literal("Page " + (page + 1) + "/" + pages), b -> {
        }));

        int y = navY + 24;
        addRenderableWidget(new StudioButton(listX, y, listW, 18, Component.literal("+ New item"), b -> {
            ItemDef created = project.addItem("new_item");
            ClientStudio.select(created);
            ClientStudio.markDirty();
            requestRebuild();
        }).accent(Theme.SUCCESS));
        addRenderableWidget(new StudioButton(listX, y + 22, listW / 2 - 2, 18, Component.literal("Duplicate"),
                b -> duplicate(project)));
        addRenderableWidget(new StudioButton(listX + listW / 2 + 2, y + 22, listW / 2 - 2, 18,
                Component.literal("Delete"), b -> delete(project)));

        // Right: editor form for the selected item.
        int fx = listX + listW + 16;
        int fy = contentY() + 26;
        int fw = Math.min(240, contentX() + contentW() - fx - 10);
        ItemDef def = ClientStudio.selected();
        if (def == null) {
            return;
        }

        label("Display name", fx, fy);
        nameField = field(fx, fy + 11, fw, def.getName(), value -> {
            def.setName(value);
            ClientStudio.markDirty();
        });

        int leftY = fy + 44;
        if (!ClientStudio.beginnerMode()) {
            label("Registry id", fx, leftY);
            idField = field(fx, leftY + 11, fw, def.getId(), value -> {
                def.setId(value);
                ClientStudio.markDirty();
            });
            leftY += 44;
        }

        label("Max stack", fx, leftY);
        stackField = field(fx, leftY + 11, 70, String.valueOf(def.getMaxStack()), value -> {
            try {
                def.setMaxStack(Integer.parseInt(value.trim()));
                ClientStudio.markDirty();
            } catch (NumberFormatException ignored) {
                // Keep the previous value while the field is mid-edit.
            }
        });

        StudioButton rarity = new StudioButton(fx + 80, leftY + 11, fw - 80, 18,
                Component.literal("Rarity: " + def.getRarity()), b -> {
            def.setRarity(nextRarity(def.getRarity()));
            ClientStudio.markDirty();
            requestRebuild();
        });
        addRenderableWidget(rarity);

        leftY += 44;
        StudioButton creative = new StudioButton(fx, leftY, fw, 18,
                Component.literal("Creative tab: " + (def.isInCreativeTab() ? "shown" : "hidden")), b -> {
            def.setInCreativeTab(!def.isInCreativeTab());
            ClientStudio.markDirty();
            requestRebuild();
        });
        addRenderableWidget(creative);

        leftY += 30;
        if (!ClientStudio.beginnerMode()) {
            label("Tooltip (one line each)", fx, leftY);
            tooltipField = field(fx, leftY + 11, fw, def.getTooltip().replace("\n", " | "), value -> {
                def.setTooltip(value.replace(" | ", "\n"));
                ClientStudio.markDirty();
            });
            leftY += 44;
        }

        int gx = fx + fw + 16;
        int previewSize = 96;
        if (gx + previewSize < contentX() + contentW()) {
            addRenderableWidget(new StudioButton(gx, leftY, 96, 18, Component.literal("Edit texture"), b -> {
                section = Section.TEXTURE;
                requestRebuild();
            }));
            addRenderableWidget(new StudioButton(gx, leftY + 22, 96, 18, Component.literal("Edit script"), b -> {
                section = Section.CODE;
                requestRebuild();
            }));
            addRenderableWidget(new StudioButton(gx, leftY + 44, 96, 18, Component.literal("Live slot"), b -> {
            }).accent(Theme.BORDER));
        }
    }

    private void duplicate(Project project) {
        ItemDef def = ClientStudio.selected();
        if (def == null) {
            return;
        }
        String id = project.uniqueId(def.getId() + "_copy");
        ItemDef copy = def.copy(id);
        copy.setName(def.getName() + " Copy");
        project.getItems().add(project.getItems().indexOf(def) + 1, copy);
        ClientStudio.select(copy);
        ClientStudio.markDirty();
        requestRebuild();
    }

    private void delete(Project project) {
        ItemDef def = ClientStudio.selected();
        if (def == null) {
            return;
        }
        project.removeItem(def);
        ClientStudio.select(project.getItems().isEmpty() ? null : project.getItems().get(0));
        ClientStudio.markDirty();
        requestRebuild();
    }

    // ------------------------------------------------------------------ texture

    private void initTexture(Project project) {
        ItemDef def = ClientStudio.selected();
        if (def == null) {
            return;
        }
        if (def.getLayers().isEmpty()) {
            def.setLayers(ItemDef.defaultLayers());
        }
        selectedLayer = Math.max(0, Math.min(selectedLayer, def.getLayers().size() - 1));
        TextureLayer layer = def.getLayers().get(selectedLayer);

        int scale = 20;
        int canvasX = contentX() + 12;
        int canvasY = contentY() + 26;
        int maxScale = Math.max(8, Math.min(scale, (contentH() - 60) / TextureOps.SIZE));
        canvas = new PixelCanvas(canvasX, canvasY, maxScale, new PixelCanvas.Source() {
            @Override
            public int[] pixels() {
                return layer.pixels();
            }

            @Override
            public void changed() {
                layer.markDirty();
                ClientStudio.markDirty();
            }
        });
        canvas.setColor(paletteColor);
        canvas.setOnPick(value -> paletteColor = value);
        addRenderableWidget(canvas);

        int toolsX = canvasX + TextureOps.SIZE * maxScale + 16;
        int toolsY = contentY() + 26;
        PixelCanvas.Tool[] tools = PixelCanvas.Tool.values();
        String[] names = {"Pencil", "Eraser", "Fill", "Line", "Rect", "Picker"};
        for (int i = 0; i < tools.length; i++) {
            final PixelCanvas.Tool tool = tools[i];
            StudioButton button = new StudioButton(toolsX, toolsY + i * 22, 86, 19,
                    Component.literal(names[i]), b -> {
                canvas.setTool(tool);
                updateToolButtons();
            });
            button.selected(i == 0);
            addRenderableWidget(button);
        }

        int paletteY = toolsY + tools.length * 22 + 10;
        for (int i = 0; i < PALETTE.length; i++) {
            final int color = PALETTE[i];
            int px = toolsX + (i % 8) * 20;
            int py = paletteY + (i / 8) * 20;
            StudioButton swatch = new StudioButton(px, py, 18, 18, Component.literal(""),
                    b -> {
                        paletteColor = color;
                        canvas.setColor(color);
                        ClientStudio.setStatus("Colour selected");
                    });
            swatch.selected(color == paletteColor);
            addRenderableWidget(swatch);
        }

        int layerX = toolsX + 170;
        int layerY = contentY() + 26;
        label("Layers", layerX, layerY - 10);
        for (int i = 0; i < def.getLayers().size() && i < 8; i++) {
            final int index = i;
            TextureLayer entry = def.getLayers().get(i);
            String text = (entry.isVisible() ? "* " : "- ") + entry.getName();
            StudioButton row = new StudioButton(layerX, layerY + i * ROW, 132, ROW - 2,
                    Component.literal(text), b -> {
                selectedLayer = index;
                requestRebuild();
            });
            row.selected(i == selectedLayer);
            addRenderableWidget(row);
        }
        int layerButtonsY = layerY + Math.min(8, def.getLayers().size()) * ROW + 4;
        addRenderableWidget(new StudioButton(layerX, layerButtonsY, 64, 18, Component.literal("+ Layer"), b -> {
            def.getLayers().add(new TextureLayer("Layer " + (def.getLayers().size() + 1)));
            selectedLayer = def.getLayers().size() - 1;
            ClientStudio.markDirty();
            requestRebuild();
        }));
        addRenderableWidget(new StudioButton(layerX + 68, layerButtonsY, 64, 18, Component.literal("Duplicate"), b -> {
            def.getLayers().add(def.getLayers().get(selectedLayer).copy());
            ClientStudio.markDirty();
            requestRebuild();
        }));
        addRenderableWidget(new StudioButton(layerX, layerButtonsY + 22, 64, 18, Component.literal("Delete"), b -> {
            if (def.getLayers().size() > 1) {
                def.getLayers().remove(selectedLayer);
                selectedLayer = Math.max(0, selectedLayer - 1);
                ClientStudio.markDirty();
                requestRebuild();
            }
        }));
        addRenderableWidget(new StudioButton(layerX + 68, layerButtonsY + 22, 64, 18,
                Component.literal("Visible"), b -> {
            layer.setVisible(!layer.isVisible());
            layer.markDirty();
            ClientStudio.markDirty();
            requestRebuild();
        }));

        addRenderableWidget(new StudioButton(layerX, layerButtonsY + 44, 64, 18,
                Component.literal("Alpha -"), b -> {
            layer.setOpacity(layer.getOpacity() - 0.1f);
            ClientStudio.markDirty();
            requestRebuild();
        }));
        addRenderableWidget(new StudioButton(layerX + 68, layerButtonsY + 44, 64, 18,
                Component.literal("Alpha +"), b -> {
            layer.setOpacity(layer.getOpacity() + 0.1f);
            ClientStudio.markDirty();
            requestRebuild();
        }));

        addRenderableWidget(new StudioButton(layerX, layerButtonsY + 66, 132, 18,
                Component.literal("Undo last stroke"), b -> {
            if (undoBuffer != null) {
                layer.pixels(undoBuffer.clone());
                ClientStudio.markDirty();
                ClientStudio.setStatus("Stroke undone");
            }
        }));

        int pathY = canvasY + TextureOps.SIZE * maxScale + 14;
        label("PNG path (import / export)", canvasX, pathY);
        texturePath = field(canvasX, pathY + 11, Math.max(180, toolsX - canvasX - 12),
                StudioPaths.exports().resolve(def.getId() + ".png").toString(), value -> {
        });
        addRenderableWidget(new StudioButton(canvasX, pathY + 33, 74, 18,
                Component.literal("Import"), b -> {
            ClientStudio.setStatus(ClientStudio.importPng(def, texturePath.getValue().trim()));
            requestRebuild();
        }));
        addRenderableWidget(new StudioButton(canvasX + 78, pathY + 33, 74, 18,
                Component.literal("Export"), b -> ClientStudio.setStatus(
                ClientStudio.exportPng(def, texturePath.getValue().trim()))));
        addRenderableWidget(new StudioButton(canvasX + 156, pathY + 33, 74, 18,
                Component.literal("Apply"), b -> {
            ClientStudio.setStatus(ClientStudio.applyToWorld());
            bump();
        }).accent(Theme.SUCCESS));
    }

    private void updateToolButtons() {
        // Tool buttons are recreated on rebuild; the canvas holds the authoritative tool.
    }

    // ------------------------------------------------------------------ code

    private void initCode(Project project) {
        ItemDef def = ClientStudio.selected();
        int editorX = contentX() + 12;
        int editorY = contentY() + 30;
        int editorW = (int) ((contentW() - 40) * 0.58);
        int editorH = Math.max(80, (contentH() - 90) / 2);

        label(def == null ? "Script (no item selected)" : "Right-click script for '" + def.getId() + "'",
                editorX, editorY - 12);
        scriptEditor = new MultiLineEditBox(font, editorX, editorY, editorW, editorH,
                Component.literal("// JavaScript runs on the server thread when the item is used\n"
                        + "api.message('Hello from ' + api.itemName());"),
                Component.literal("Script"));
        scriptEditor.setCharacterLimit(20000);
        scriptEditor.setValue(def == null ? "" : def.getScript());
        scriptEditor.setValueListener(value -> {
            if (def != null) {
                def.setScript(value);
                ClientStudio.markDirty();
            }
        });
        addRenderableWidget(scriptEditor);

        int sideX = editorX + editorW + 12;
        int sideW = contentX() + contentW() - sideX - 8;
        addRenderableWidget(new StudioButton(sideX, editorY, Math.min(120, sideW), 20,
                Component.literal("Run script"), b -> {
            String source = scriptEditor == null ? "" : scriptEditor.getValue();
            ScriptEngine.Result result = ScriptEngine.run(source, Map.of("source", "editor"));
            StringBuilder sb = new StringBuilder();
            if (!result.output().isBlank()) {
                sb.append(result.output()).append('\n');
            }
            sb.append(result.ok() ? "OK in " + result.millis() + " ms" : "ERROR: " + result.error());
            scriptOutput = sb.toString();
            if (def != null) {
                ClientStudio.markDirty();
            }
        }).accent(Theme.SUCCESS));
        addRenderableWidget(new StudioButton(sideX, editorY + 24, Math.min(120, sideW), 20,
                Component.literal("Template"), b -> {
            if (def != null) {
                def.setScript(defaultScript(def));
                requestRebuild();
            }
        }));

        int previewY = editorY + editorH + 26;
        addRenderableWidget(new StudioButton(editorX, previewY, 130, 18,
                Component.literal("Preview Java"), b -> {
            javaPreview = generateJavaPreview(project);
            javaPreviewPage = 0;
        }));
        addRenderableWidget(new StudioButton(editorX + 134, previewY, 60, 18, Component.literal("PgUp"),
                b -> javaPreviewPage = Math.max(0, javaPreviewPage - 14)));
        addRenderableWidget(new StudioButton(editorX + 198, previewY, 60, 18, Component.literal("PgDn"),
                b -> javaPreviewPage += 14));
    }

    private String defaultScript(ItemDef def) {
        return "// Runs on the server when a player right-clicks " + def.getName() + ".\n"
                + "// Available: api (message, give, heal, health, playerName), player, level, stack\n"
                + "api.message('You use ' + api.itemName() + '.');\n"
                + "log('script ran for ' + api.playerName());\n";
    }

    private String generateJavaPreview(Project project) {
        try {
            Path previewRoot = StudioPaths.exports().resolve(".preview");
            var result = com.modforge.studio.build.ModGenerator.generate(project, previewRoot);
            Path registry = result.directory().resolve("src/main/java")
                    .resolve(project.getPackageName().replace('.', '/')).resolve("ItemRegistry.java");
            return Files.isRegularFile(registry) ? Files.readString(registry) : "(no output)";
        } catch (Exception e) {
            return "Preview failed: " + e.getMessage();
        }
    }

    // ------------------------------------------------------------------ build

    private void initBuild(Project project) {
        int x = contentX() + 12;
        int y = contentY() + 26;
        addRenderableWidget(new StudioButton(x, y, 140, 20, Component.literal("Generate project"),
                b -> ClientStudio.setStatus(ClientStudio.exportProject())));
        addRenderableWidget(new StudioButton(x + 146, y, 140, 20, Component.literal("Build jar"),
                b -> ClientStudio.setStatus(ClientStudio.startBuild())).accent(Theme.SUCCESS));
        addRenderableWidget(new StudioButton(x + 292, y, 80, 20, Component.literal("Log up"),
                b -> logScroll = Math.max(0, logScroll - 10)));
        addRenderableWidget(new StudioButton(x + 376, y, 80, 20, Component.literal("Log down"),
                b -> logScroll += 10));
    }

    // ------------------------------------------------------------------ projects

    private void initProjects() {
        int x = contentX() + 12;
        int y = contentY() + 26;
        List<String> names;
        try {
            names = ClientStudio.store().list();
        } catch (Exception e) {
            names = List.of();
        }
        int pages = Math.max(1, (names.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(0, Math.min(page, pages - 1));

        label("Stored projects", x, y - 12);
        for (int i = 0; i < PAGE_SIZE; i++) {
            int index = page * PAGE_SIZE + i;
            if (index >= names.size()) {
                break;
            }
            String name = names.get(index);
            StudioButton row = new StudioButton(x, y + i * ROW, 200, ROW - 1, Component.literal(name), b -> {
                ClientStudio.open(name);
                section = Section.ITEMS;
                requestRebuild();
            });
            row.selected(ClientStudio.project().getName().equalsIgnoreCase(name));
            addRenderableWidget(row);
        }
        int navY = y + PAGE_SIZE * ROW + 2;
        addRenderableWidget(new StudioButton(x, navY, 34, 18, Component.literal("<"),
                b -> {
                    page = Math.max(0, page - 1);
                    requestRebuild();
                }));
        addRenderableWidget(new StudioButton(x + 38, navY, 34, 18, Component.literal(">"),
                b -> {
                    page = Math.min(pages - 1, page + 1);
                    requestRebuild();
                }));
        addRenderableWidget(new StudioButton(x + 76, navY, 120, 18,
                Component.literal("Page " + (page + 1) + "/" + pages), b -> {
        }));

        int formY = navY + 26;
        label("New project", x, formY);
        newProjectField = field(x, formY + 11, 200, "New Mod", value -> {
        });
        addRenderableWidget(new StudioButton(x, formY + 33, 96, 18, Component.literal("Create"), b -> {
            String name = newProjectField == null ? "" : newProjectField.getValue().trim();
            if (!name.isEmpty()) {
                ClientStudio.newProject(name);
                section = Section.ITEMS;
                requestRebuild();
            }
        }).accent(Theme.SUCCESS));
        addRenderableWidget(new StudioButton(x + 100, formY + 33, 100, 18, Component.literal("Delete"), b -> {
            String name = newProjectField == null ? "" : newProjectField.getValue().trim();
            if (!name.isEmpty()) {
                ClientStudio.deleteProject(name);
                requestRebuild();
            }
        }).accent(Theme.DANGER));

        addRenderableWidget(new StudioButton(x + 240, formY + 33, 170, 18,
                Component.literal("Reveal projects folder"), b -> {
            try {
                net.minecraft.Util.getPlatform().openFile(StudioPaths.projects().toFile());
            } catch (Exception e) {
                ClientStudio.setStatus("Could not open folder: " + e.getMessage());
            }
        }));
    }

    // ------------------------------------------------------------------ settings

    private void initSettings() {
        int x = contentX() + 12;
        int y = contentY() + 26;
        modeButton = new StudioButton(x, y, 200, 20,
                Component.literal("Mode: " + (ClientStudio.beginnerMode() ? "Beginner" : "Advanced")), b -> {
            ClientStudio.setBeginnerMode(!ClientStudio.beginnerMode());
            modeButton.setMessage(Component.literal("Mode: "
                    + (ClientStudio.beginnerMode() ? "Beginner" : "Advanced")));
            ClientStudio.setStatus(ClientStudio.beginnerMode()
                    ? "Beginner mode: simpler forms"
                    : "Advanced mode: registry ids, tooltips and layers");
        });
        addRenderableWidget(modeButton);
        addRenderableWidget(new StudioButton(x, y + 26, 200, 20, Component.literal("Save settings + project"),
                b -> ClientStudio.save()));
    }

    // ------------------------------------------------------------------ helpers

    private final List<String[]> labels = new ArrayList<>();

    private void label(String text, int x, int y) {
        labels.add(new String[]{text, String.valueOf(x), String.valueOf(y)});
    }

    private void drawLabels(GuiGraphics graphics) {
        for (String[] entry : labels) {
            graphics.drawString(font, entry[0], Integer.parseInt(entry[1]), Integer.parseInt(entry[2]),
                    Theme.MUTED, false);
        }
    }

    private EditBox field(int x, int y, int w, String value, java.util.function.Consumer<String> onChange) {
        EditBox box = new EditBox(font, x, y, w, 18, Component.literal(""));
        box.setMaxLength(512);
        box.setValue(value == null ? "" : value);
        box.setResponder(onChange);
        addRenderableWidget(box);
        return box;
    }

    private void bump() {
        requestRebuild();
    }

    private String nextRarity(String current) {
        return switch (current) {
            case "COMMON" -> "UNCOMMON";
            case "UNCOMMON" -> "RARE";
            case "RARE" -> "EPIC";
            default -> "COMMON";
        };
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (rebuildPending) {
            rebuildPending = false;
            rebuild();
        }
        graphics.fill(0, 0, width, height, Theme.BG);

        // Rail
        graphics.fill(0, 0, RAIL_W, height, Theme.PANEL_DEEP);
        graphics.fill(RAIL_W - 1, 0, RAIL_W, height, Theme.BORDER);
        graphics.drawString(font, "MOD FORGE", 10, 12, Theme.ACCENT, false);
        graphics.drawString(font, "STUDIO", 10, 21, Theme.MUTED, false);

        // Top bar
        graphics.fill(RAIL_W, 0, width, TOP_H, Theme.PANEL);
        graphics.fill(RAIL_W, TOP_H - 1, width, TOP_H, Theme.BORDER);
        Project project = ClientStudio.project();
        String title = project.getName() + (ClientStudio.isDirty() ? " *" : "");
        graphics.drawString(font, title, RAIL_W + 12, 8, Theme.TEXT, false);
        graphics.drawString(font, "namespace " + project.getNamespace() + "  |  items "
                        + project.getItems().size() + "/80 slots  |  " + section.label,
                RAIL_W + 12, 19, Theme.MUTED, false);

        // Content panel
        Theme.panel(graphics, contentX() - 6, contentY() - 6, contentW() + 12, contentH() + 12);

        dirtyLabels(graphics);
        drawLabels(graphics);

        super.render(graphics, mouseX, mouseY, partialTick);

        renderSectionExtras(graphics, mouseX, mouseY);

        // Status bar
        int statusY = height - 22;
        graphics.fill(RAIL_W, statusY, width, statusY + 1, Theme.BORDER);
        graphics.drawString(font, ClientStudio.status(), RAIL_W + 12, statusY + 6, Theme.MUTED, false);
        graphics.drawString(font, "M opens studio  |  Esc closes", width - 190, statusY + 6,
                Theme.BORDER, false);
    }

    private void dirtyLabels(GuiGraphics graphics) {
        Project project = ClientStudio.project();
        int x = contentX() + 12;
        int y = contentY() + 20;
        switch (section) {
            case OVERVIEW -> {
                graphics.drawString(font, "Project files: " + StudioPaths.projects(), x, y - 14,
                        Theme.MUTED, false);
            }
            case ITEMS -> {
                graphics.drawString(font, "Items", x, y - 12, Theme.TEXT, false);
                ItemDef def = ClientStudio.selected();
                if (def != null) {
                    int fx = x + 192;
                    graphics.drawString(font, "live slot: dynamic_" + ClientStudio.selectedSlot()
                            + "  |  layers: " + def.getLayers().size(), fx, y - 12, Theme.MUTED, false);
                }
            }
            case TEXTURE -> {
                ItemDef def = ClientStudio.selected();
                if (def != null) {
                    graphics.drawString(font, "Editing '" + def.getName() + "'", x, y - 14,
                            Theme.TEXT, false);
                }
            }
            case CODE -> {
                graphics.drawString(font, "Code Studio", x, y - 18, Theme.TEXT, false);
            }
            case BUILD -> {
                graphics.drawString(font, "Build", x, y - 14, Theme.TEXT, false);
            }
            case PROJECTS -> {
                graphics.drawString(font, "Projects", x, y - 20, Theme.TEXT, false);
            }
            case SETTINGS -> {
                graphics.drawString(font, "Settings", x, y - 18, Theme.TEXT, false);
            }
        }
        if (project.getItems().size() > 80) {
            graphics.drawString(font, "Only the first 80 items are live; all are exported.", x,
                    contentY() + contentH() - 22, Theme.WARN, false);
        }
    }

    private void renderSectionExtras(GuiGraphics graphics, int mouseX, int mouseY) {
        Project project = ClientStudio.project();
        int x = contentX() + 12;
        int y = contentY() + 26;
        switch (section) {
            case OVERVIEW -> renderOverviewText(graphics, project, x, y);
            case ITEMS -> renderItemPreview(graphics, project, mouseX, mouseY);
            case TEXTURE -> renderTextureExtras(graphics, project, x, y, mouseX, mouseY);
            case CODE -> renderCodeExtras(graphics, x, y);
            case BUILD -> renderBuildExtras(graphics, project, x, y);
            case PROJECTS -> {
            }
            case SETTINGS -> renderSettingsText(graphics, x, y);
        }
    }

    private void renderOverviewText(GuiGraphics graphics, Project project, int x, int y) {
        int infoY = y + 100;
        graphics.drawString(font, "Applied items need a slot at startup: Mod Forge Studio pre-registers 80",
                x, infoY, Theme.MUTED, false);
        graphics.drawString(font, "generic item slots, so an authored item becomes a real item stack with",
                x, infoY + 10, Theme.MUTED, false);
        graphics.drawString(font, "its own name, rarity, stack size and texture. Nothing is registered after",
                x, infoY + 20, Theme.MUTED, false);
        graphics.drawString(font, "the game starts; Apply writes textures into a generated resource pack and",
                x, infoY + 30, Theme.MUTED, false);
        graphics.drawString(font, "sends the project to the server.", x, infoY + 40, Theme.MUTED, false);

        int guideY = infoY + 62;
        graphics.drawString(font, "1. Add an item    2. Paint a texture    3. Apply    4. Export a jar",
                x, guideY, Theme.ACCENT, false);
        graphics.drawString(font, "Export folder: " + StudioPaths.exports(), x, guideY + 14,
                Theme.MUTED, false);
        graphics.drawString(font, "Scripts run sandboxed on the server thread; Java code is exported, never",
                x, guideY + 28, Theme.MUTED, false);
        graphics.drawString(font, "executed live.", x + 330, guideY + 28, Theme.MUTED, false);
    }

    private void renderItemPreview(GuiGraphics graphics, Project project, int mouseX, int mouseY) {
        ItemDef def = ClientStudio.selected();
        if (def == null) {
            return;
        }
        int px = contentX() + contentW() - 130;
        int py = contentY() + 40;
        if (px < contentX() + 260) {
            return;
        }
        Theme.inset(graphics, px - 8, py - 24, 124, 148);
        graphics.drawString(font, "Preview", px, py - 18, Theme.MUTED, false);
        drawScaledTexture(graphics, def, px, py, 96, 1.0f);
    }

    private void renderTextureExtras(GuiGraphics graphics, Project project, int x, int y,
                                     int mouseX, int mouseY) {
        ItemDef def = ClientStudio.selected();
        if (def == null || canvas == null) {
            return;
        }
        TextureLayer layer = def.getLayers().get(selectedLayer);
        int infoX = contentX() + contentW() - 150;
        int infoY = contentY() + 40;
        if (infoX > canvas.getX() + canvas.getWidth() + 280) {
            Theme.inset(graphics, infoX - 8, infoY - 24, 140, 128);
            graphics.drawString(font, "Composite", infoX, infoY - 18, Theme.MUTED, false);
            drawScaledTexture(graphics, def, infoX, infoY, 64, 1.0f);
            graphics.drawString(font, "layer " + (selectedLayer + 1) + "/" + def.getLayers().size(),
                    infoX, infoY + 72, Theme.MUTED, false);
            graphics.drawString(font, "alpha " + Math.round(layer.getOpacity() * 100) + "%",
                    infoX, infoY + 82, Theme.MUTED, false);
        }
        String hover = canvas.hoverX() >= 0 && canvas.hoverY() >= 0
                ? "pixel " + canvas.hoverX() + "," + canvas.hoverY()
                : "pixel -, -";
        graphics.drawString(font, hover + "   colour 0x"
                + String.format(Locale.ROOT, "%08X", canvas.color()), canvas.getX(),
                canvas.getY() + canvas.getHeight() + 2, Theme.MUTED, false);

        int paletteY = canvas.getY() + canvas.getHeight() + 40;
        graphics.drawString(font, "Selected colour:", canvas.getX(), paletteY, Theme.MUTED, false);
        graphics.fill(canvas.getX() + 96, paletteY - 2, canvas.getX() + 114, paletteY + 14,
                paletteColor | 0xFF000000);
        Theme.border(graphics, canvas.getX() + 96, paletteY - 2, 18, 16, Theme.BORDER);
    }

    private void renderCodeExtras(GuiGraphics graphics, int x, int y) {
        int editorX = x;
        int editorW = (int) ((contentW() - 40) * 0.58);
        int editorH = Math.max(80, (contentH() - 90) / 2);
        int sideX = editorX + editorW + 12;
        int sideW = contentX() + contentW() - sideX - 8;

        Theme.inset(graphics, sideX, y + 52, sideW, Math.max(30, editorH - 52));
        graphics.drawString(font, "Output", sideX + 4, y + 57, Theme.MUTED, false);
        drawWrapped(graphics, scriptOutput.isBlank() ? "Run the script to see output." : scriptOutput,
                sideX + 4, y + 70, sideW - 8, 8);

        graphics.drawString(font, "Scripts are sandboxed (no Java classes, "
                + ScriptEngine.BUDGET_MS + " ms budget) and run on the server when the item is used.",
                editorX, y + editorH + 12, Theme.MUTED, false);

        int previewY = y + editorH + 46;
        Theme.inset(graphics, editorX, previewY + 22, contentW() - 30, contentH() - (previewY - y) - 30);
        if (javaPreview.isEmpty()) {
            graphics.drawString(font, "Press 'Preview Java' to see the generated ItemRegistry.java",
                    editorX + 4, previewY + 28, Theme.MUTED, false);
            return;
        }
        String[] lines = javaPreview.split("\n");
        int maxLines = Math.max(1, (contentH() - (previewY - y) - 40) / 9);
        int start = Math.min(javaPreviewPage, Math.max(0, lines.length - 1));
        int end = Math.min(lines.length, start + maxLines);
        for (int i = start; i < end; i++) {
            graphics.drawString(font, lines[i], editorX + 4, previewY + 28 + (i - start) * 9,
                    Theme.TEXT, false);
        }
        graphics.drawString(font, "lines " + (start + 1) + "-" + end + " of " + lines.length,
                editorX + contentW() - 160, previewY + 4, Theme.MUTED, false);
    }

    private void renderBuildExtras(GuiGraphics graphics, Project project, int x, int y) {
        graphics.drawString(font, "Exports: " + StudioPaths.exports(), x, y + 28, Theme.MUTED, false);
        Path dir = ClientStudio.lastExportDirectory();
        graphics.drawString(font, "Project dir: " + (dir == null ? "(not generated yet)" : dir),
                x, y + 40, Theme.MUTED, false);
        GradleBuilder.BuildJob job = GradleBuilder.job(project.getName());
        String state = job == null ? "no build yet" : job.state() + " (exit " + job.exitCode() + ")";
        graphics.drawString(font, "Build: " + state + "   jars: "
                        + (dir == null ? 0 : GradleBuilder.jarCount(dir)),
                x, y + 52, job != null && "FAILED".equals(job.state()) ? Theme.DANGER : Theme.TEXT, false);

        int logY = y + 72;
        int logH = contentH() - 120;
        Theme.inset(graphics, x - 4, logY - 4, contentW() - 24, logH + 8);
        if (job == null) {
            graphics.drawString(font, "Generate a project, then Build: the build runs in its own process,",
                    x + 2, logY + 2, Theme.MUTED, false);
            graphics.drawString(font, "so the game stays responsive while Gradle works.",
                    x + 2, logY + 12, Theme.MUTED, false);
            return;
        }
        List<String> log = job.log();
        int lines = Math.max(1, logH / 9);
        int start = Math.max(0, Math.min(log.size() - lines, logScroll));
        graphics.enableScissor(x - 2, logY - 2, x - 2 + contentW() - 28, logY + logH);
        for (int i = 0; i < lines && start + i < log.size(); i++) {
            String line = log.get(start + i);
            int color = line.startsWith("BUILD FAILED") || line.contains("error:")
                    ? Theme.DANGER : (line.startsWith("BUILD SUCCESSFUL") ? Theme.SUCCESS : Theme.MUTED);
            graphics.drawString(font, line, x + 2, logY + 2 + i * 9, color, false);
        }
        graphics.disableScissor();
    }

    private void renderSettingsText(GuiGraphics graphics, int x, int y) {
        int ty = y + 60;
        graphics.drawString(font, "Studio files", x, ty, Theme.TEXT, false);
        graphics.drawString(font, "projects:  " + StudioPaths.projects(), x, ty + 12, Theme.MUTED, false);
        graphics.drawString(font, "exports:   " + StudioPaths.exports(), x, ty + 22, Theme.MUTED, false);
        graphics.drawString(font, "pack:      " + StudioPaths.resourcePack(), x, ty + 32, Theme.MUTED, false);
        graphics.drawString(font, "server:    " + StudioPaths.serverProjects(), x, ty + 42, Theme.MUTED, false);

        int ay = ty + 66;
        graphics.drawString(font, "Mod Forge Studio 1.0.0", x, ay, Theme.TEXT, false);
        graphics.drawString(font, "Targets Minecraft 1.21.2 / NeoForge 21.2.1-beta / Java 21", x, ay + 12,
                Theme.MUTED, false);
        graphics.drawString(font, "Live textures are client-side: they are written into the generated",
                x, ay + 30, Theme.MUTED, false);
        graphics.drawString(font, "resource pack and applied with a resource reload.", x, ay + 40,
                Theme.MUTED, false);
        graphics.drawString(font, "Scripts are JavaScript only. Generated Java is compiled by the",
                x, ay + 54, Theme.MUTED, false);
        graphics.drawString(font, "exporter, never executed inside the running game.", x, ay + 64,
                Theme.MUTED, false);
    }

    private void drawScaledTexture(GuiGraphics graphics, ItemDef def, int x, int y, int size, float alpha) {
        int[] pixels = def.composite();
        int scale = Math.max(1, size / TextureOps.SIZE);
        for (int py = 0; py < TextureOps.SIZE; py++) {
            for (int px = 0; px < TextureOps.SIZE; px++) {
                int color = pixels[py * TextureOps.SIZE + px];
                if ((color >>> 24) == 0) {
                    boolean even = ((px + py) & 1) == 0;
                    color = even ? 0xFF2E323C : 0xFF3A3F4B;
                }
                graphics.fill(x + px * scale, y + py * scale, x + (px + 1) * scale,
                        y + (py + 1) * scale, color);
            }
        }
        Theme.border(graphics, x, y, scale * TextureOps.SIZE, scale * TextureOps.SIZE, Theme.BORDER);
    }

    private void drawWrapped(GuiGraphics graphics, String text, int x, int y, int maxWidth, int lineHeight) {
        for (String paragraph : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (font.width(candidate) > maxWidth && !line.isEmpty()) {
                    graphics.drawString(font, line.toString(), x, y, Theme.TEXT, false);
                    y += lineHeight;
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(candidate);
                }
            }
            if (!line.isEmpty()) {
                graphics.drawString(font, line.toString(), x, y, Theme.TEXT, false);
                y += lineHeight;
            }
            if (y > height - 30) {
                return;
            }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (getFocused() != null && getFocused().keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        ClientStudio.save();
        if (minecraft != null) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
