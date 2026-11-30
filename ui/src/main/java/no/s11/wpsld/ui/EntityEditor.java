/*
 * Copyright 2026 The University of Manchester, UK
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package no.s11.wpsld.ui;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Bounds;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.TraversalDirection;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.util.StringConverter;

import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.fluentui.FluentUiRegularAL;
import org.kordamp.ikonli.fluentui.FluentUiRegularMZ;
import org.kordamp.ikonli.javafx.FontIcon;

import no.s11.wpsld.crate.Crate;
import no.s11.wpsld.crate.CrateChecks;
import no.s11.wpsld.crate.CrateDocument;
import no.s11.wpsld.crate.CrateTerms;
import no.s11.wpsld.lookup.DOI;
import no.s11.wpsld.crate.Entity;
import no.s11.wpsld.lookup.GeoNames;
import no.s11.wpsld.lookup.ORCID;
import no.s11.wpsld.lookup.ROR;
import no.s11.wpsld.crate.Places;
import no.s11.wpsld.lookup.PRONOMFormats;
import no.s11.wpsld.lookup.SPDXLicenses;
import no.s11.wpsld.form.CrateDefinedFields;
import no.s11.wpsld.form.EntityTypes;
import no.s11.wpsld.form.FieldTier;
import no.s11.wpsld.form.FormField;
import no.s11.wpsld.form.FormFields;
import no.s11.wpsld.form.Labels;
import no.s11.wpsld.form.ProfileFormFields;
import no.s11.wpsld.form.ValueKind;
import no.s11.wpsld.soss.ClassDef;
import no.s11.wpsld.soss.PropertyDef;
import no.s11.wpsld.soss.SchemaFromJsonLd;

/**
 * Edits one {@link Entity} of a crate: its types, chosen with a
 * {@link TypeSelector}, its <code>@id</code> and a form of its properties.
 * <p>
 * Which fields the form shows is decided by {@link FormFields}; for now every
 * schema.org property of the types, later narrowed down by a profile. The
 * form reads from and writes to the entity, so changing the types keeps the
 * values; those the types don't have are listed separately, with suggestions
 * of types that have them.
 */
public class EntityEditor extends ScrollPane {
	/** Key of the property a field's control edits, in its node properties */
	private static final String PROPERTY = "wpsld.property";
	/** How many types to suggest for values without fields */
	private static final int SUGGESTIONS = 3;

	private final SchemaFromJsonLd schema;
	private FormFields formFields;
	/** The crate, for the types and properties it defines itself, if given */
	private Supplier<Crate> crate;
	/** The form fields with the crate's own, as of the form shown */
	private FormFields shownFields;
	/** The crate's root data entity, whose form may differ (profile rules for the root) */
	private final Supplier<Entity> root;
	private final EntityTypes entityTypes;
	/** Type and property names as written in RO-Crates, e.g. File */
	private final CrateTerms terms;
	/** The crate's entities, to suggest as references */
	private final Supplier<List<Entity>> crateEntities;
	/** Called after the entity is changed */
	private final Runnable onChange;
	/** After a change that is a step of its own, see {@link #setOnStep} */
	private Runnable onStep = () -> {
	};
	/** Opens a web address, e.g. in the browser */
	/** Show another entity, e.g. one a reference links to */
	private Consumer<Entity> show = e -> {
	};
	/**
	 * Where an @id leads, to open: a web address, or the file or folder
	 * beside the crate it names; none for #local and _:blank ones
	 */
	private Function<String, Optional<String>> address = id -> Optional.empty();
	private Consumer<String> browse = address -> {
	};
	private Consumer<Window> typeHelp;
	/** Creates a new entity of the given type in the crate */
	private final Function<String, Entity> newEntity;
	/** Changes an entity's @id in the crate, updating references (or merging) */
	private final BiConsumer<Entity, String> renameEntity;

	private final VBox form = new VBox(8);
	private Entity entity;
	/** True while an @id change is applied */
	private boolean renaming;
	/** Show the groups as a notebook rather than a list */
	/** How the form is laid out, as the style wants it */
	private FormLayout layout = FormLayout.LIST;
	/** The tabs of the notebook while building it */
	private final List<Notebook.Tab> notebookTabs = new ArrayList<>();
	/** Fields on each page of the notebook */
	static final int FIELDS_PER_PAGE = 8;
	/**
	 * Properties also shown under @id, as simple text fields for their first
	 * value; all their values are edited in their group (Thing)
	 */
	static final List<String> HEADER = List.of("name", "description");
	/**
	 * Properties of the entity shown also edited under @id with all their
	 * values: for the root, its parts and mentions ({@link Crate#ROOT_LINKS})
	 */
	private List<String> headerLinks = List.of();
	/** Labels of the fields of the entity shown, by property */
	private final Map<String, String> labels = new HashMap<>();
	/** What the fields of the entity shown take, by property */
	private final Map<String, List<ClassDef>> ranges = new HashMap<>();
	/** How to show the current values again, for the editors of each property */
	private final Map<String, List<Reload>> reloads = new HashMap<>();

	/** Shows the entity's values again, unless they were edited in source */
	private record Reload(Object source, Runnable reload) {
	}
	/** The form's groups of fields */
	private final List<FieldGroup> groups = new ArrayList<>();
	/** Text of the property search, kept while the same entity is shown */
	private String propertyQuery = "";
	private final Label noMatches = new Label("No matching properties");
	/** The map's tiles for places */
	private MapTiles mapTiles = MapTiles.NONE;
	/** Asks the user for a place in GeoNames, starting from a name */
	private Function<String, Optional<GeoNames.Place>> findPlace = name -> Optional.empty();
	/** Asks the user for a work by DOI, starting from a DOI or its title */
	private Function<String, Optional<DOI.Work>> findWork = query -> Optional.empty();
	/** Fields that cite or refer to works, which may be found by DOI */
	private static final Set<String> WORK_FIELDS = Set.of("citation", "isBasedOn", "subjectOf");
	/** Types of works that usually have a DOI, e.g. articles */
	private static final List<URI> PUBLICATIONS = Stream
			.of("ScholarlyArticle", "Book", "Chapter", "Report", "Thesis")
			.map(t -> URI.create("http://schema.org/" + t)).toList();
	/** Asks the user for a person in ORCID, starting from a name */
	private Function<String, Optional<ORCID.Person>> findPerson = name -> Optional.empty();
	/** Asks the user for an organisation in ROR, and its name, starting from a name */
	private Function<String, Optional<OrganizationFinder.Chosen>> findOrganization = name -> Optional.empty();
	/** Asks the user for a file format of PRONOM, starting from a search */
	private Function<String, Optional<PRONOMFormats.Format>> findFormat = query -> Optional.empty();
	/** Asks the user for a licence of the SPDX License List */
	private Supplier<Optional<SPDXLicenses.License>> findLicense = Optional::empty;
	/** Where the map of an entity was left, kept while the form is rebuilt */
	private record MapState(Entity entity, int zoom, double latitude, double longitude) {
	}
	private MapState mapState;

	public EntityEditor(SchemaFromJsonLd schema, FormFields formFields, Supplier<List<Entity>> crateEntities,
			Supplier<Entity> root, Runnable onChange, Function<String, Entity> newEntity,
			BiConsumer<Entity, String> renameEntity) {
		this.schema = schema;
		this.formFields = formFields;
		this.terms = new CrateTerms(schema);
		this.entityTypes = new EntityTypes(terms);
		this.crateEntities = crateEntities;
		this.root = root;
		this.onChange = onChange;
		this.newEntity = newEntity;
		this.renameEntity = renameEntity;
		form.setPadding(new Insets(10));
		setContent(form);
		setFitToWidth(true);
	}

	/**
	 * The crate edited, whose own definitions of types and properties
	 * (<code>rdfs:Class</code>, <code>rdf:Property</code>) add to the form
	 * fields, see {@link CrateDefinedFields}.
	 */
	public void setCrate(Supplier<Crate> crate) {
		this.crate = crate;
	}

	/** The form fields for the form shown: those chosen, with the crate's own */
	private FormFields fields() {
		return shownFields != null ? shownFields : formFields;
	}

	/**
	 * Use other form fields, e.g. another profile, for the entity shown and
	 * those edited after.
	 */
	public void setFormFields(FormFields formFields) {
		this.formFields = Objects.requireNonNull(formFields);
		shownFields = null;
		if (entity != null) {
			showForm();
		}
	}

	/**
	 * Show and edit an entity.
	 */
	public void edit(Entity entity) {
		if (entity != this.entity) {
			propertyQuery = "";
		}
		this.entity = Objects.requireNonNull(entity);
		showForm();
	}

	/**
	 * Show no form, as no entity is edited: e.g. after it was removed, or
	 * while several just added are selected, so that a form isn't made for
	 * each
	 *
	 * @param why     What to say instead, e.g. "No entity selected"
	 * @param actions What can be done, e.g. a button adding the file
	 *                selected to the crate
	 */
	public void editNone(String why, javafx.scene.Node... actions) {
		entity = null;
		propertyQuery = "";
		Label none = new Label(why);
		none.setId("noEntity");
		none.setWrapText(true);
		none.getStyleClass().add("dim-text");
		VBox box = new VBox(8, none);
		box.getChildren().addAll(actions);
		box.setPadding(new Insets(12));
		form.getChildren().setAll(box);
	}

	/**
	 * Let the user choose a type to add to the entity, e.g. for a new entity.
	 */
	public void chooseType() {
		TypeSelector selector = new TypeSelector(schema, otherTypes(), guessedTypes(), getScene().getWindow());
		selector.getDialogPane().addEventFilter(KeyEvent.KEY_PRESSED, event -> {
			if (typeHelp != null && HelpDialog.isHelpShortcut(event)) {
				event.consume();
				typeHelp.accept(selector.getDialogPane().getScene().getWindow());
			}
		});
		selector.showAndWait().ifPresent(this::addType);
	}

	void setTypeHelp(Consumer<Window> typeHelp) {
		this.typeHelp = Objects.requireNonNull(typeHelp);
	}

	/**
	 * Types to offer outside schema.org: those the profile names, then those
	 * the crate defines, written as its <code>@context</code> names them,
	 * then the RO-Crate context's, e.g. RepositoryCollection and
	 * ComputationalWorkflow.
	 */
	private List<ClassDef> otherTypes() {
		Map<URI, ClassDef> others = new LinkedHashMap<>();
		Optional<CrateDefinedFields> crateFields = fields() instanceof CrateDefinedFields c ? Optional.of(c)
				: Optional.empty();
		Set<URI> defined = crateFields.flatMap(CrateDefinedFields::getDefinitions)
				.map(d -> d.classRules().values().stream().flatMap(r -> r.types().stream()).map(URI::create)
						.collect(Collectors.toSet()))
				.orElse(Set.of());
		for (URI iri : fields().otherTypes()) {
			Optional<ClassDef> ofTheCrate = crateFields.filter(c -> defined.contains(iri))
					.flatMap(c -> typeOfTheCrate(c.termFor(iri), "Defined in the crate: " + iri));
			others.put(iri, ofTheCrate.orElseGet(() -> terms.otherClass(iri,
					Optional.of("From the profile " + fields().getName() + ": " + iri))));
		}
		terms.contextClasses().forEach(c -> others.putIfAbsent(c.getID(), c));
		return List.copyOf(others.values());
	}

	/**
	 * Types used in the crate but defined nowhere, to offer apart as guesses
	 */
	private List<ClassDef> guessedTypes() {
		if (!(fields() instanceof CrateDefinedFields c)) {
			return List.of();
		}
		return c.undefinedTypes(terms).entrySet().stream()
				.map(t -> typeOfTheCrate(t.getKey(), "Defined nowhere, but used in the crate by " + t.getValue()
						+ (t.getValue() == 1 ? " entity" : " entities") + ": a guess"))
				.flatMap(Optional::stream).toList();
	}

	/**
	 * A type as the crate writes it, e.g. <code>SiteVisit</code>, as a kind of
	 * Thing; none for a name that is no IRI reference (e.g. with spaces)
	 */
	private Optional<ClassDef> typeOfTheCrate(String written, String comment) {
		ClassDef thing = schema.getClasses().get(URI.create("http://schema.org/Thing"));
		try {
			return Optional.of(new ClassDef(new URI(written), Optional.of(written), Optional.of(comment),
					() -> thing == null ? List.of() : List.of(thing)));
		} catch (URISyntaxException e) {
			return Optional.empty();
		}
	}

	private Optional<ClassDef> classDef(String typeName) {
		return terms.classDef(typeName);
	}

	/**
	 * Add a type to the entity, following {@link EntityTypes}: a subclass
	 * replaces its superclasses, unrelated types are kept side by side. If
	 * existing types already imply the added type (it is a superclass of
	 * them), ask whether to add it anyway or replace those types with it.
	 */
	private void addType(ClassDef added) {
		List<String> types = entity.getTypes();
		List<String> implying = entityTypes.implying(types, added);
		if (implying.isEmpty()) {
			changeTypes(entityTypes.add(types, added));
			return;
		}
		ButtonType addAnyway = new ButtonType("Add anyway");
		ButtonType replace = new ButtonType("Replace");
		String existing = String.join(" and ", implying);
		Alert alert = new Alert(AlertType.CONFIRMATION,
				existing + (implying.size() == 1 ? " is" : " are") + " already a kind of " + terms.name(added)
						+ ". Add " + terms.name(added) + " anyway, or replace " + existing + " with it?",
				addAnyway, replace, ButtonType.CANCEL);
		alert.initOwner(getScene().getWindow());
		alert.setHeaderText("Add " + terms.name(added));
		alert.showAndWait().ifPresent(choice -> {
			if (choice == addAnyway) {
				changeTypes(entityTypes.add(types, added));
			} else if (choice == replace) {
				changeTypes(entityTypes.replaceImplying(types, added));
			}
		});
	}

	private void removeType(String type) {
		// Removing the last type falls back to Thing
		changeTypes(entityTypes.remove(entity.getTypes(), type));
	}

	private void changeTypes(List<String> types) {
		// Only the types change; values are kept on the entity
		entity.setTypes(types);
		showForm();
		onChange.run();
		onStep.run();
	}

	/**
	 * The entity's types as removable chips, and a button to add more.
	 */
	private FlowPane typeChips() {
		FlowPane chips = new FlowPane(6, 6);
		for (String type : entity.getTypes()) {
			Label name = new Label(type);
			name.setStyle("-fx-font-weight: bold;");
			classDef(type).flatMap(ClassDef::getComment).map(EntityEditor::tooltip).ifPresent(name::setTooltip);
			Button remove = iconButton("×", FluentUiRegularAL.DISMISS_12);
			remove.getStyleClass().add("chip-remove");
			remove.setId(id("removeType", type));
			remove.setTooltip(new Tooltip("Remove the type " + type));
			// Removing the last type falls back to Thing, so a lone Thing stays
			remove.setDisable(!entityTypes.canRemove(entity.getTypes(), type));
			remove.setOnAction(e -> removeType(type));
			HBox chip = new HBox(4, name, remove);
			chip.setId(id("type", type));
			chip.setAlignment(Pos.CENTER_LEFT);
			chip.getStyleClass().add("type-chip");
			chips.getChildren().add(chip);
		}
		Button add = new Button("Add type…");
		add.setId("addType");
		add.setOnAction(e -> chooseType());
		chips.getChildren().add(add);
		// Types the profile requires, e.g. Dataset for the root; a subtype will do
		for (URI required : fields().requiredTypes(typeIris(), entity == root.get())) {
			Optional<ClassDef> schemaClass = Optional.ofNullable(schema.getClasses().get(required));
			boolean has = schemaClass.map(c -> entityTypes.isA(entity.getTypes(), c))
					.orElse(typeIris().stream().map(URI::toString).map(CrateDocument::normalise)
							.anyMatch(CrateDocument.normalise(required.toString())::equals));
			if (!has) {
				// Outside schema.org, e.g. pcdm:Collection: named as the context names it
				ClassDef requiredClass = schemaClass.orElseGet(() -> terms.otherClass(required, Optional.empty()));
				String name = terms.name(requiredClass);
				Label notice = new Label("Required type: " + name);
				notice.setId(id("requiredType", name));
				notice.getStyleClass().add("error-text");
				notice.setStyle("-fx-font-weight: bold;");
				notice.setTooltip(tooltip("The profile " + fields().getName() + " requires this entity to be a "
						+ name + " (or a kind of " + name + ")"));
				chips.getChildren().add(notice);
				Button addRequired = new Button("Add " + name);
				addRequired.setId(id("addRequiredType", name));
				addRequired.setOnAction(e -> addType(requiredClass));
				chips.getChildren().add(addRequired);
			}
		}
		return chips;
	}

	/**
	 * The entity's types as IRIs, also those outside schema.org.
	 */
	private Set<URI> typeIris() {
		return fields().typesOf(entity, terms);
	}

	/**
	 * Types that have the given properties, those having the most first.
	 */
	private List<Map.Entry<ClassDef, Long>> suggestTypes(List<String> propertyNames) {
		return propertyNames.stream().map(terms::propertyDef).flatMap(Optional::stream).flatMap(p -> p.getDomainIncludes().stream())
				.filter(c -> !schema.isSuperseded(c))
				.collect(Collectors.groupingBy(Function.identity(), Collectors.counting())).entrySet().stream()
				.sorted(Map.Entry.<ClassDef, Long>comparingByValue().reversed()
						.thenComparing(e -> terms.name(e.getKey())))
				.limit(SUGGESTIONS).toList();
	}

	private void showForm() {
		// The crate's definitions as they are now, e.g. a property just added
		shownFields = crate == null ? formFields : CrateDefinedFields.of(formFields, crate.get());
		form.getChildren().clear();

		GridPane header = grid();
		TextField idField = new TextField(entity.getId());
		idField.setId("entityId");
		EntityClipboard.guard(idField, false);
		// Applied when done (Enter or leaving the field), not on every key,
		// as intermediate identifiers could clash with other entities
		// The entity of this form, even if focus leaves the field because
		// another entity was selected
		Entity edited = entity;
		Runnable applyId = () -> {
			// Skip if another entity is shown now (e.g. after merging), or
			// while already renaming: a confirmation dialog takes the focus
			if (edited != entity || renaming) {
				return;
			}
			String id = idField.getText().strip();
			if (id.isEmpty() || id.equals(edited.getId())) {
				idField.setText(edited.getId());
				return;
			}
			renaming = true;
			try {
				renameEntity.accept(edited, id);
			} finally {
				renaming = false;
			}
		};
		idField.setOnAction(e -> applyId.run());
		idField.focusedProperty().addListener((obs, was, focused) -> {
			if (!focused) {
				applyId.run();
			}
		});
		// Open where the @id leads, as the preview's link does
		Button openId = iconButton("↗", FluentUiRegularMZ.OPEN_16);
		openId.setId("openId");
		Runnable updateOpenId = () -> {
			Optional<String> to = address.apply(idField.getText().strip());
			openId.setDisable(to.isEmpty());
			openId.setTooltip(new Tooltip(to.map(a -> "Open " + a).orElse("Not a web address or a file to open")));
		};
		updateOpenId.run();
		idField.textProperty().addListener((obs, old, v) -> updateOpenId.run());
		openId.setOnAction(e -> address.apply(idField.getText().strip()).ifPresent(browse));
		HBox.setHgrow(idField, Priority.ALWAYS);
		HBox idRow = new HBox(4, idField, openId);
		idRow.setAlignment(Pos.CENTER_LEFT);
		header.addRow(0, new Label("@type"), typeChips());
		header.addRow(1, new Label("@id"), idRow);
		form.getChildren().add(header);
		noMatches.setVisible(false);
		noMatches.setManaged(false);
		form.getChildren().add(noMatches);
		groups.clear();

		notebookTabs.clear();
		reloads.clear();
		List<FormField> fields = new ArrayList<>(fields().fieldsFor(typeIris(), entity == root.get()));
		// Guesses last: properties used in the crate with its types, defined nowhere
		if (fields() instanceof CrateDefinedFields crateFields) {
			Set<String> known = fields.stream().map(FormField::name).collect(Collectors.toSet());
			crateFields.guessedFieldsFor(entity, terms).stream().filter(f -> !known.contains(f.name()))
					.forEach(fields::add);
		}
		labels.clear();
		ranges.clear();
		fields.forEach(f -> labels.putIfAbsent(f.name(), f.label()));
		fields.forEach(f -> ranges.putIfAbsent(f.name(), f.range()));
		// name and description under @id too, as every entity should have a
		// name: plain text, while their group allows several values or links
		int headerRow = 2;
		for (String property : HEADER) {
			Optional<FormField> field = fields.stream().filter(f -> f.name().equals(property)).findFirst();
			if (field.isPresent()) {
				header.addRow(headerRow++, fieldLabel(field.get()), headerEditor(field.get()));
			}
		}
		// The root's parts and mentions too, which link the crate's entities
		// to it: all their values, as in their group
		headerLinks = entity == root.get() ? Crate.ROOT_LINKS : List.of();
		for (String property : headerLinks) {
			Optional<FormField> field = fields.stream().filter(f -> f.name().equals(property)).findFirst();
			if (field.isPresent()) {
				header.addRow(headerRow++, fieldLabel(field.get()), new FieldEditor(field.get(), true).node());
			}
		}
		// A work's DOI, its details filled in from it
		boolean doiId = DOI.doiOf(entity.getId()).isPresent() && entity.getId().startsWith("http");
		if (doiId || PUBLICATIONS.stream().anyMatch(this::isA)) {
			Label doi = new Label("DOI");
			doi.setId("label-doi");
			header.addRow(headerRow++, doi, doiEditor(doiId));
		}
		// A person's ORCID iD, looked up rather than typed
		if (isA(PERSON)) {
			Label orcid = new Label("ORCID");
			orcid.setId("label-orcid");
			header.addRow(headerRow++, orcid, orcidEditor());
		}
		// An organisation's ROR identifier, looked up rather than typed
		if (isA(ORGANIZATION)) {
			Label ror = new Label("ROR");
			ror.setId("label-ror");
			header.addRow(headerRow++, ror, rorEditor());
		}
		// Where a place is, on a map, rather than as coordinates to type
		if (isA(PLACE) || entity.getTypes().contains("Geometry") || isA(GEO_COORDINATES)) {
			Label location = new Label("Location");
			location.setId("label-location");
			GridPane.setValignment(location, VPos.TOP);
			header.addRow(headerRow++, location, locationEditor());
		}
		if (!layout.notebook()) {
			// A search, not a field to fill in: small, on the right
			TextField search = new TextField(propertyQuery);
			search.setId("propertySearch");
			EntityClipboard.guard(search, false);
			search.setPromptText("Search properties");
			search.setPrefColumnCount(14);
			search.textProperty().addListener((obs, old, query) -> {
				boolean starting = old.isBlank() && !query.isBlank();
				propertyQuery = query;
				applySearch(starting);
			});
			// A magnifier inside it, for styles that show one (see macos.css)
			Region magnifier = new Region();
			magnifier.getStyleClass().add("search-icon");
			magnifier.setMouseTransparent(true);
			StackPane.setAlignment(magnifier, Pos.CENTER_LEFT);
			search.getStyleClass().add("search-field");
			StackPane searchField = new StackPane(search, magnifier);
			Region spacer = new Region();
			HBox.setHgrow(spacer, Priority.ALWAYS);
			HBox searchBar = new HBox(spacer, searchField);
			form.getChildren().add(searchBar);
		}
		Set<String> fieldNames = fields.stream().map(FormField::name).collect(Collectors.toSet());

		// Retired properties of the types: editable when in use, and found by
		// the search when named exactly, e.g. to add one on purpose
		List<FormField> retiredFields = fields().retiredFieldsFor(typeIris()).stream()
				.filter(f -> !fieldNames.contains(f.name())).toList();
		retiredFields.forEach(f -> labels.putIfAbsent(f.name(), f.label()));
		retiredFields.forEach(f -> ranges.putIfAbsent(f.name(), f.range()));
		Set<String> retiredNames = retiredFields.stream().map(FormField::name).collect(Collectors.toSet());
		long retiredInUse = retiredFields.stream().filter(f -> entity.get(f.name()).isPresent()).count();

		// Values the current type has no field for, e.g. after changing type
		List<String> others = entity.getValues().keySet().stream()
				.filter(name -> !fieldNames.contains(name) && !retiredNames.contains(name)).toList();
		GridPane grid = others.isEmpty() ? null : grid();
		if (!others.isEmpty()) {
			int row = 0;
			for (String name : others) {
				// One row per value, as other properties with several have
				VBox value = new VBox(4);
				for (JsonNode each : entity.getAll(name)) {
					TextField field = new TextField(text(each));
					field.setEditable(false);
					value.getChildren().add(field);
				}
				Button remove = new Button("Remove");
				remove.setOnAction(e -> {
					entity.set(name, Optional.empty());
					showForm();
					onChange.run();
				});
				Label label = new Label(label(name));
				label.setId(id("label", name));
				label.setTooltip(new Tooltip(name));
				// Beside its first value
				GridPane.setValignment(label, VPos.TOP);
				label.setPadding(new Insets(4, 0, 0, 0));
				GridPane.setValignment(remove, VPos.TOP);
				grid.addRow(row++, label, value, remove);
				Optional<Label> retired = retiredNote(name);
				if (retired.isPresent()) {
					grid.add(retired.get(), 1, row++, 2, 1);
				}
			}
			List<Map.Entry<ClassDef, Long>> suggestions = suggestTypes(others);
			if (!suggestions.isEmpty()) {
				FlowPane suggest = new FlowPane(6, 6, new Label("Suggest type:"));
				for (Map.Entry<ClassDef, Long> suggestion : suggestions) {
					Button addSuggested = new Button("Add type " + terms.name(suggestion.getKey()) + " ("
							+ suggestion.getValue() + " of " + others.size() + ")");
					addSuggested.setId(id("suggestType", terms.name(suggestion.getKey())));
					suggestion.getKey().getComment().map(Labels::plainText).map(EntityEditor::tooltip).ifPresent(addSuggested::setTooltip);
					addSuggested.setOnAction(e -> addType(suggestion.getKey()));
					suggest.getChildren().add(addSuggested);
				}
				grid.add(suggest, 0, row, 3, 1);
			}
		}
		String otherTitle = "Not properties of " + String.join(", ", entity.getTypes()) + " ("
				+ (others.size() + retiredInUse) + ")";
		if (layout.notebook()) {
			if (grid != null || retiredInUse > 0) {
				List<FormField> inUse = retiredFields.stream().filter(f -> entity.get(f.name()).isPresent()).toList();
				VBox page = new VBox(8);
				page.setId("otherProperties");
				if (grid != null) {
					page.getChildren().add(grid);
				}
				page.getChildren().add(fieldsGrid(inUse, new LinkedHashMap<>()));
				notebookTabs.add(new Notebook.Tab("Not of type", new Notebook.Page(otherTitle, () -> page)));
			}
		} else if (grid != null || !retiredFields.isEmpty()) {
			// Hidden while it has nothing to show
			FieldGroup otherGroup = new FieldGroup(otherTitle, retiredFields, true,
					f -> entity.get(f.name()).isEmpty(), grid);
			otherGroup.pane.setId("otherProperties");
			groups.add(otherGroup);
			form.getChildren().add(otherGroup.pane);
		}

		Map<String, List<FormField>> byGroup = fields.stream()
				.collect(Collectors.groupingBy(FormField::group, LinkedHashMap::new, Collectors.toList()));
		if (layout.notebook()) {
			showNotebook(byGroup);
			return;
		}
		// Groups of a profile's required and suggested properties first and
		// open; then the vocabulary's, of which only the most specific opens
		// when there are none of the profile's
		boolean profileGroups = fields.stream()
				.anyMatch(f -> f.tier() != FieldTier.OTHER && f.tier() != FieldTier.GUESSED);
		boolean first = true;
		for (Map.Entry<String, List<FormField>> group : byGroup.entrySet()) {
			List<FormField> groupFields = group.getValue();
			boolean hasValues = groupFields.stream().anyMatch(f -> entity.get(f.name()).isPresent());
			boolean other = groupFields.get(0).tier() == FieldTier.OTHER;
			boolean guessed = groupFields.get(0).tier() == FieldTier.GUESSED;
			String title = groupTitle(group.getKey(), other) + " (" + groupFields.size() + ")";
			// The vocabulary's other groups open, if in use, with only those
			// in use until asked for all (e.g. CreativeWork's hundred), other
			// than those the header shows (e.g. the root's thousands of parts)
			FieldGroup fieldGroup = other && hasValues && !(first && !profileGroups)
					? new FieldGroup(title, groupFields, f -> entity.get(f.name()).isPresent()
							&& !HEADER.contains(f.name()) && !headerLinks.contains(f.name()))
					: new FieldGroup(title, groupFields,
							guessed ? hasValues : !other || hasValues || (first && !profileGroups));
			if (guessed) {
				// Greyed, as a guess
				fieldGroup.pane.getStyleClass().add("guessed");
				fieldGroup.pane.setId("guessedProperties");
			}
			if (other) {
				first = false;
			}
			groups.add(fieldGroup);
			form.getChildren().add(fieldGroup.pane);
		}
		if (!propertyQuery.isBlank()) {
			// Still searching, e.g. after adding a type
			applySearch(true);
		}
	}

	private static final URI PLACE = URI.create("http://schema.org/Place");
	private static final URI PERSON = URI.create("http://schema.org/Person");
	private static final URI ORGANIZATION = URI.create("http://schema.org/Organization");
	private static final URI GEO_COORDINATES = URI.create("http://schema.org/GeoCoordinates");
	private static final URI URL = URI.create("http://schema.org/URL");

	/** Whether the entity is of the class or one of its subclasses */
	private boolean isA(URI type) {
		return typeIris().stream().map(schema.getClasses()::get).filter(Objects::nonNull)
				.anyMatch(c -> c.getSelfAndSuperClasses().stream().anyMatch(s -> s.getID().equals(type)));
	}

	private Optional<Entity> crateEntity(String id) {
		return crateEntities.get().stream().filter(e -> e.getId().equals(id)).findFirst();
	}

	/**
	 * A work's DOI: for a DOI as <code>@id</code>, filling in what the DOI's
	 * agency has (keeping values it has); otherwise finding the DOI by its
	 * name, which becomes its <code>@id</code>.
	 */
	private Node doiEditor(boolean doiId) {
		Entity edited = entity;
		Button button = new Button(doiId ? "Fill in from DOI" : "Find DOI…");
		button.setId(doiId ? "fillFromDoi" : "findDoi");
		button.setMinWidth(Region.USE_PREF_SIZE);
		button.setTooltip(new Tooltip(doiId ? "Add what Crossref or DataCite has about it, keeping what it has"
				: "Look it up in Crossref and DataCite by its title"));
		String query = doiId ? DOI.doiOf(edited.getId()).orElseThrow()
				: edited.get("name").map(JsonNode::asText).orElse("");
		button.setOnAction(e -> findWork.apply(query).ifPresent(found -> {
			DOI.describe(edited, found, crateEntities.get(), this::newEntityWithId);
			onChange.run();
			String id = edited.getId();
			// Its DOI, unless it has an identifier of its own
			if (!id.equalsIgnoreCase(found.iri()) && (id.startsWith("#") || id.startsWith("_:") || doiId)) {
				renameEntity.accept(edited, found.iri());
			} else {
				showForm();
			}
		}));
		HBox box = new HBox(8, button);
		box.setAlignment(Pos.CENTER_LEFT);
		if (doiId) {
			Hyperlink link = new Hyperlink(DOI.doiOf(edited.getId()).orElseThrow());
			link.setId("doiLink");
			link.setOnAction(e -> browse.accept(edited.getId()));
			box.getChildren().add(link);
		}
		return box;
	}

	/**
	 * A new entity of the crate, with this <code>@id</code>, or a new one
	 * for null; it is not linked from anywhere yet, so its identifier can
	 * just change.
	 */
	private Entity newEntityWithId(String type, String id) {
		Entity created = newEntity.apply(type);
		if (id != null) {
			created.setId(id);
		}
		return created;
	}

	/**
	 * The person's ORCID iD, if their <code>@id</code> is one, and finding
	 * them in ORCID by name, which gives them their ORCID iD as
	 * <code>@id</code> (merging if the crate has them already).
	 */
	private Node orcidEditor() {
		Entity edited = entity;
		Button find = new Button("Find in ORCID…");
		find.setId("findPerson");
		find.setMinWidth(Region.USE_PREF_SIZE);
		find.setTooltip(new Tooltip("Look the person up in ORCID by their name"));
		find.setOnAction(e -> findPerson.apply(edited.get("name").map(JsonNode::asText).orElse(""))
				.ifPresent(found -> {
					ORCID.describe(edited, found);
					onChange.run();
					String id = edited.getId();
					// Their ORCID iD, unless they have an identifier of their own
					if (!id.equals(found.iri())
							&& (id.startsWith("#") || id.startsWith("_:") || ORCID.idOf(id).isPresent())) {
						renameEntity.accept(edited, found.iri());
					} else {
						showForm();
					}
				}));
		Node shown;
		Optional<String> id = edited.getId().startsWith(ORCID.NAMESPACE) ? ORCID.idOf(edited.getId())
				: Optional.empty();
		if (id.isPresent()) {
			Hyperlink link = new Hyperlink(id.get());
			link.setId("orcidLink");
			link.setTooltip(new Tooltip("Open their ORCID record"));
			link.setOnAction(e -> browse.accept(edited.getId()));
			shown = link;
		} else {
			Label none = new Label("No ORCID iD as @id yet");
			none.setId("orcidNone");
			none.getStyleClass().add("dim-text");
			shown = none;
		}
		HBox box = new HBox(8, find, shown);
		box.setAlignment(Pos.CENTER_LEFT);
		return box;
	}

	/** What can be looked up and added, as Insert in the menu bar offers */
	enum Lookup {
		PLACE, PERSON, ORGANIZATION, PUBLICATION, LICENSE, FORMAT
	}

	/**
	 * Look up something, e.g. a place in GeoNames, and add it to the crate,
	 * not linked from anywhere: the crate's entity for it, if it has one,
	 * else a new one described from the lookup.
	 *
	 * @return The entity, or empty if the user cancelled
	 */
	public Optional<Entity> lookUp(Lookup lookup) {
		Optional<String> id = switch (lookup) {
		case PLACE -> findPlace.apply("").map(this::addPlace);
		case PERSON -> findPerson.apply("").map(this::addPerson);
		case ORGANIZATION -> findOrganization.apply("").map(this::addOrganization);
		case PUBLICATION -> findWork.apply("").map(this::addWork);
		case LICENSE -> findLicense.get().map(this::addLicense);
		case FORMAT -> findFormat.apply("").map(this::addFormat);
		};
		return id.flatMap(this::crateEntity);
	}

	/**
	 * The crate's entity for the place found in GeoNames, or a new one with
	 * its GeoNames identifier: its <code>@id</code>.
	 */
	private String addPlace(GeoNames.Place found) {
		if (crateEntity(found.iri()).isEmpty()) {
			Entity place = newEntityWithId("Place", found.iri());
			GeoNames.describe(place, found, this::crateEntity, () -> newEntity.apply("Geometry"));
		}
		return found.iri();
	}

	/**
	 * The crate's entity for the work found by DOI (whatever the DOI's
	 * case), or a new one with its DOI as <code>@id</code>: its
	 * <code>@id</code>.
	 */
	private String addWork(DOI.Work found) {
		Optional<Entity> existing = crateEntities.get().stream()
				.filter(e -> e.getId().equalsIgnoreCase(found.iri())).findFirst();
		if (existing.isPresent()) {
			return existing.get().getId();
		}
		Entity work = newEntityWithId(found.type(), found.iri());
		DOI.describe(work, found, crateEntities.get(), this::newEntityWithId);
		return found.iri();
	}

	/**
	 * The crate's entity for the person found in ORCID, or a new one with
	 * their ORCID iD as <code>@id</code>: its <code>@id</code>.
	 */
	private String addPerson(ORCID.Person found) {
		if (crateEntity(found.iri()).isEmpty()) {
			ORCID.describe(newEntityWithId("Person", found.iri()), found);
		}
		return found.iri();
	}

	/**
	 * The crate's entity for the organisation found in ROR, or a new one
	 * with its ROR identifier as <code>@id</code>: its <code>@id</code>.
	 */
	private String addOrganization(OrganizationFinder.Chosen found) {
		String iri = found.organization().iri();
		if (crateEntity(iri).isEmpty()) {
			ROR.describe(newEntityWithId("Organization", iri), found.organization(), found.name(),
					this::crateEntity, this::newEntityWithId);
		}
		return iri;
	}

	/**
	 * The crate's entity for the file format chosen from PRONOM, or a new
	 * one with its PRONOM address: its <code>@id</code>.
	 */
	private String addFormat(PRONOMFormats.Format format) {
		if (crateEntity(format.iri()).isEmpty()) {
			PRONOMFormats.describe(newEntityWithId("WebPage", format.iri()), format);
		}
		return format.iri();
	}

	/**
	 * The crate's entity for the licence chosen from the SPDX License List,
	 * or a new one with its SPDX IRI and identifier: its <code>@id</code>.
	 */
	private String addLicense(SPDXLicenses.License license) {
		if (crateEntity(license.iri()).isEmpty()) {
			SPDXLicenses.describe(newEntityWithId("CreativeWork", license.iri()), license, this::crateEntity,
					id -> newEntityWithId("PropertyValue", id));
		}
		return license.iri();
	}

	/**
	 * The organisation's ROR identifier, if its <code>@id</code> is one, and
	 * finding it in ROR by name, which gives it its ROR identifier as
	 * <code>@id</code> (merging if the crate has it already) and the name
	 * chosen.
	 */
	private Node rorEditor() {
		Entity edited = entity;
		Button find = new Button("Find in ROR…");
		find.setId("findOrganization");
		find.setMinWidth(Region.USE_PREF_SIZE);
		find.setTooltip(new Tooltip("Look the organisation up in ROR by its name"));
		find.setOnAction(e -> findOrganization.apply(edited.get("name").map(JsonNode::asText).orElse(""))
				.ifPresent(found -> {
					ROR.describe(edited, found.organization(), found.name(), this::crateEntity,
							this::newEntityWithId);
					onChange.run();
					String id = edited.getId();
					String iri = found.organization().iri();
					// Its ROR identifier, unless it has an identifier of its own
					if (!id.equals(iri) && (id.startsWith("#") || id.startsWith("_:") || ROR.idOf(id).isPresent())) {
						renameEntity.accept(edited, iri);
					} else {
						showForm();
					}
				}));
		Node shown;
		Optional<String> id = edited.getId().startsWith(ROR.NAMESPACE) ? ROR.idOf(edited.getId()) : Optional.empty();
		if (id.isPresent()) {
			Hyperlink link = new Hyperlink(id.get());
			link.setId("rorLink");
			link.setTooltip(new Tooltip("Open its ROR record"));
			link.setOnAction(e -> browse.accept(edited.getId()));
			shown = link;
		} else {
			Label none = new Label("No ROR identifier as @id yet");
			none.setId("rorNone");
			none.getStyleClass().add("dim-text");
			shown = none;
		}
		HBox box = new HBox(8, find, shown);
		box.setAlignment(Pos.CENTER_LEFT);
		return box;
	}

	/**
	 * A map of where the entity is, a click on it moving it there, and for a
	 * place a search of GeoNames.
	 */
	private Node locationEditor() {
		Entity edited = entity;
		MapView map = new MapView(mapTiles);
		map.setBrowse(address -> browse.accept(address));
		Optional<Places.Area> where = Places.of(edited, this::crateEntity);
		Label coordinates = new Label();
		coordinates.setId("locationCoordinates");
		coordinates.setWrapText(true);
		coordinates.getStyleClass().add("dim-text");
		Runnable describe = () -> coordinates.setText(map.getShown()
				.map(a -> a.isPoint()
						? String.format(Locale.ROOT, "Latitude %.6f, longitude %.6f — click the map to move it",
								a.latitude(), a.longitude())
						: String.format(Locale.ROOT, "An area around latitude %.4f, longitude %.4f", a.latitude(),
								a.longitude()))
				.orElse("Not set: " + (isA(PLACE) ? "find the place, or " : "") + "click the map where it is"));
		if (mapState != null && mapState.entity() == edited) {
			map.mark(where);
			map.setView(mapState.zoom(), mapState.latitude(), mapState.longitude());
		} else {
			map.show(where);
		}
		describe.run();
		map.setOnPick((latitude, longitude) -> {
			Places.setPoint(edited, latitude, longitude, this::crateEntity, () -> newEntity.apply("Geometry"));
			mapState = new MapState(edited, map.getZoom(), map.getLatitude(), map.getLongitude());
			map.mark(Places.of(edited, this::crateEntity));
			describe.run();
			onChange.run();
			// New or changed values, e.g. geo linking a new Geometry
			showForm();
		});
		VBox box = new VBox(6);
		if (isA(PLACE)) {
			Button find = new Button("Find place…");
			find.setId("findPlace");
			find.setTooltip(new Tooltip("Look the place up in GeoNames by its name"));
			find.setOnAction(e -> findPlace.apply(edited.get("name").map(JsonNode::asText).orElse(""))
					.ifPresent(found -> {
						GeoNames.describe(edited, found, this::crateEntity, () -> newEntity.apply("Geometry"));
						mapState = null;
						onChange.run();
						// Its GeoNames identifier, unless it has an identifier of
						// its own (merging if the crate has the place already)
						String id = edited.getId();
						if (!id.equals(found.iri()) && (id.startsWith("#") || id.startsWith("_:")
								|| GeoNames.idOf(id).isPresent())) {
							renameEntity.accept(edited, found.iri());
						} else {
							showForm();
						}
					}));
			// The button keeps its text; the coordinates wrap instead
			find.setMinWidth(Region.USE_PREF_SIZE);
			HBox.setHgrow(coordinates, Priority.ALWAYS);
			HBox findBar = new HBox(8, find, coordinates);
			findBar.setAlignment(Pos.CENTER_LEFT);
			box.getChildren().add(findBar);
		} else {
			box.getChildren().add(coordinates);
		}
		box.getChildren().add(map);
		return box;
	}

	/**
	 * A group's title: the vocabulary's by type, the profile's by its name,
	 * the crate's own as they are (see {@link CrateDefinedFields})
	 */
	private String groupTitle(String group, boolean other) {
		if (other) {
			return "From " + group;
		}
		return group.equals(ProfileFormFields.REQUIRED) || group.equals(ProfileFormFields.SUGGESTED)
				? group + " by " + fields().getName()
				: group;
	}

	/**
	 * The groups as tabs of a notebook in the style of OS/2's Properties
	 * notebook, each with pages of {@link #FIELDS_PER_PAGE} fields.
	 */
	private void showNotebook(Map<String, List<FormField>> byGroup) {
		for (Map.Entry<String, List<FormField>> group : byGroup.entrySet()) {
			List<FormField> groupFields = group.getValue();
			boolean other = groupFields.get(0).tier() == FieldTier.OTHER;
			String title = groupTitle(group.getKey(), other);
			List<Notebook.Page> pages = new ArrayList<>();
			for (int from = 0; from < groupFields.size(); from += FIELDS_PER_PAGE) {
				List<FormField> page = groupFields.subList(from, Math.min(from + FIELDS_PER_PAGE, groupFields.size()));
				pages.add(new Notebook.Page(title, () -> fieldsGrid(page, new LinkedHashMap<>())));
			}
			notebookTabs.add(new Notebook.Tab(group.getKey(), pages));
		}
		Notebook notebook = new Notebook();
		notebook.setId("notebook");
		notebook.getTabs().setAll(notebookTabs);
		VBox.setVgrow(notebook, Priority.ALWAYS);
		form.getChildren().add(notebook);
	}

	/**
	 * A button for a small action, such as removing a value: its text, e.g.
	 * "×", and an icon that a style may show instead (see win11.css), which
	 * colours and sizes it. The text stays for screen readers.
	 */
	static Button iconButton(String text, Ikon icon) {
		FontIcon graphic = new FontIcon(icon);
		graphic.getStyleClass().add("icon");
		Button button = new Button(text, graphic);
		button.getStyleClass().add("icon-button");
		// Never squeezed to "...", e.g. beside a long value
		button.setMinWidth(Region.USE_PREF_SIZE);
		return button;
	}

	/**
	 * Lay the form out as a style wants it, e.g. as a notebook of tabs and
	 * pages rather than a list of folding groups.
	 */
	public void setFormLayout(FormLayout layout) {
		this.layout = layout;
		setFitToHeight(layout.notebook());
		if (entity != null) {
			showForm();
		}
	}

	/**
	 * Show only the properties whose name contains the search text, opening
	 * the groups that have such properties and folding the others; or,
	 * when the search is cleared, everything as before the search.
	 */
	private void applySearch(boolean starting) {
		String query = propertyQuery.strip().toLowerCase(Locale.ROOT);
		groups.forEach(g -> g.filter(query.isEmpty() ? null : query, starting));
		noMatches.setVisible(!query.isEmpty() && groups.stream().noneMatch(g -> g.hasMatches(query)));
		noMatches.setManaged(noMatches.isVisible());
	}

	private static boolean matches(FormField field, String query) {
		return field.name().toLowerCase(Locale.ROOT).contains(query)
				|| field.label().toLowerCase(Locale.ROOT).contains(query);
	}

	/**
	 * A titled group of fields, built when first opened, whose rows can be
	 * filtered by the property search.
	 */
	private class FieldGroup {
		private final TitledPane pane;
		private final List<FormField> fields;
		/** Label and editor of each field, once built */
		private final Map<FormField, List<Node>> rows = new LinkedHashMap<>();
		/** Fields shown only when the search names them, e.g. retired ones not in use */
		private final Predicate<FormField> onlyWhenNamed;
		/** Shown above the fields, e.g. values of unknown properties */
		private final Node before;
		/** Whether the group was open before the search started, to restore it */
		private boolean expandedBeforeSearch;
		/**
		 * The fields in use, if only those are to be made until asked for
		 * all (or searched), as a group may have a hundred
		 */
		private Optional<Predicate<FormField>> brief = Optional.empty();

		FieldGroup(String title, List<FormField> fields, boolean expanded) {
			this(title, fields, expanded, field -> false, null);
		}

		/** A group open with only its fields in use, until asked for all */
		FieldGroup(String title, List<FormField> fields, Predicate<FormField> inUse) {
			this(title, fields, true, field -> false, null, Optional.of(inUse));
		}

		FieldGroup(String title, List<FormField> fields, boolean expanded, Predicate<FormField> onlyWhenNamed,
				Node before) {
			this(title, fields, expanded, onlyWhenNamed, before, Optional.empty());
		}

		private FieldGroup(String title, List<FormField> fields, boolean expanded,
				Predicate<FormField> onlyWhenNamed, Node before, Optional<Predicate<FormField>> brief) {
			this.brief = brief.filter(inUse -> fields.stream().anyMatch(inUse.negate()));
			this.fields = fields;
			this.onlyWhenNamed = onlyWhenNamed;
			this.before = before;
			expandedBeforeSearch = expanded;
			pane = new TitledPane(title, null);
			// Meant to be fast, not pretty
			pane.setAnimated(false);
			pane.setExpanded(expanded);
			if (expanded) {
				build();
			}
			pane.expandedProperty().addListener((obs, was, now) -> {
				if (now) {
					build();
				}
			});
			if (expanded) {
				filter(null, false);
			}
		}

		private void build() {
			if (pane.getContent() != null) {
				return;
			}
			if (brief.isEmpty()) {
				GridPane grid = fieldsGrid(fields, rows);
				pane.setContent(before == null ? grid : new VBox(8, before, grid));
				return;
			}
			GridPane grid = fieldsGrid(fields.stream().filter(brief.get()).toList(), rows);
			Hyperlink all = new Hyperlink("Show all " + fields.size() + " properties");
			all.setId(id("showAll", pane.getText().replaceAll(" \\(\\d+\\)$", "")));
			all.setOnAction(e -> buildAll());
			pane.setContent(before == null ? new VBox(8, grid, all) : new VBox(8, before, grid, all));
		}

		/** Every field made, after only those in use were */
		private void buildAll() {
			if (brief.isPresent()) {
				brief = Optional.empty();
				rows.clear();
				pane.setContent(null);
				build();
			}
		}

		boolean hasMatches(String query) {
			return fields.stream().anyMatch(f -> matches(f, query));
		}

		private boolean matches(FormField field, String query) {
			if (!onlyWhenNamed.test(field)) {
				return EntityEditor.matches(field, query);
			}
			return field.name().equalsIgnoreCase(query) || field.label().equalsIgnoreCase(query);
		}

		/**
		 * Hide the group while it shows no fields and nothing else.
		 */
		private void showIfAny() {
			// Rows exist once the group was opened
			boolean any = before != null || (rows.isEmpty() ? fields.stream().anyMatch(f -> !onlyWhenNamed.test(f))
					: rows.values().stream().anyMatch(nodes -> nodes.get(0).isManaged()));
			pane.setVisible(any);
			pane.setManaged(any);
		}

		/**
		 * Show only the fields matching the query (in lower case), or all
		 * of them as before the search if the query is null.
		 */
		void filter(String query, boolean starting) {
			if (query == null) {
				rows.forEach((field, nodes) -> show(nodes, !onlyWhenNamed.test(field)));
				pane.setExpanded(expandedBeforeSearch);
				showIfAny();
				return;
			}
			if (starting) {
				expandedBeforeSearch = pane.isExpanded();
			}
			if (!hasMatches(query)) {
				pane.setExpanded(false);
				rows.forEach((field, nodes) -> show(nodes, !onlyWhenNamed.test(field)));
				showIfAny();
				return;
			}
			build();
			// Not only those in use, as it may be one of the others
			buildAll();
			rows.forEach((field, nodes) -> show(nodes, matches(field, query)));
			pane.setExpanded(true);
			showIfAny();
		}

		private static void show(List<Node> nodes, boolean visible) {
			nodes.forEach(node -> {
				node.setVisible(visible);
				node.setManaged(visible);
			});
		}
	}

	/**
	 * A grid with a row of label and editor for each field.
	 *
	 * @param rows Filled with each field's label and editor
	 */
	private GridPane fieldsGrid(List<FormField> fields, Map<FormField, List<Node>> rows) {
		GridPane grid = grid();
		int row = 0;
		for (FormField field : fields) {
			Label label = fieldLabel(field);
			// The description, shown with the [?] button
			VBox editor = new VBox(4, new FieldEditor(field).node());
			retiredNote(field.name()).ifPresent(editor.getChildren()::add);
			field.comment().ifPresent(comment -> {
				// Made on asking, as a form has a hundred or more of them
				Supplier<VBox> describe = () -> {
					Label text = new Label(Labels.plainText(comment));
					text.setWrapText(true);
					text.getStyleClass().add("dim-text");
					VBox description = new VBox(2, text);
					description.setId(id("description", field.name()));
					// The full definition, e.g. https://schema.org/datePublished
					String address = field.property().toString();
					if (address.startsWith("http://schema.org/") || address.startsWith("https://schema.org/")) {
						String page = "https://schema.org/" + address.substring(address.indexOf("schema.org/") + 11);
						Hyperlink link = new Hyperlink(page.substring("https://".length()));
						link.setId(id("definition", field.name()));
						link.setTooltip(new Tooltip("Open in the browser"));
						link.setOnAction(e -> browse.accept(page));
						description.getChildren().add(link);
					}
					return description;
				};
				Button help;
				if (layout.popoverHelp()) {
					// ⓘ, as on macOS ? opens the app's help
					help = iconButton("i", FluentUiRegularAL.INFO_16);
					help.getStyleClass().add("info-button");
					help.setOnAction(e -> showPopover(help, describe.get()));
				} else {
					help = iconButton("?", FluentUiRegularMZ.QUESTION_CIRCLE_16);
					help.setOnAction(e -> {
						Optional<Node> shown = editor.getChildren().stream()
								.filter(n -> id("description", field.name()).equals(n.getId())).findFirst();
						if (shown.isPresent()) {
							editor.getChildren().remove(shown.get());
						} else {
							editor.getChildren().add(describe.get());
						}
					});
				}
				help.getStyleClass().add("help-button");
				help.setId(id("help", field.name()));
				help.setTooltip(new Tooltip("What " + field.label() + " is for"));
				help.setFocusTraversable(false);
				label.setGraphic(help);
				label.setContentDisplay(ContentDisplay.RIGHT);
			});
			// For styles that divide the rows (see macos.css)
			label.getStyleClass().add("form-label");
			editor.getStyleClass().add("form-value");
			grid.addRow(row++, label, editor);
			rows.put(field, List.of(label, editor));
		}
		if (row > 0) {
			grid.getChildren().subList(grid.getChildren().size() - 2, grid.getChildren().size())
					.forEach(n -> n.getStyleClass().add("last-row"));
		}
		return grid;
	}

	/**
	 * Show a field's description in a popover below its ⓘ button, closed by
	 * clicking elsewhere or Escape.
	 */
	private static void showPopover(Node owner, VBox description) {
		Popup popup = new Popup();
		popup.setAutoHide(true);
		popup.setHideOnEscape(true);
		VBox box = new VBox(description);
		box.getStyleClass().add("popover");
		box.setMaxWidth(380);
		description.getChildren().forEach(n -> {
			if (n instanceof Label text) {
				text.setMaxWidth(360);
			}
		});
		popup.getContent().setAll(box);
		Bounds bounds = owner.localToScreen(owner.getBoundsInLocal());
		popup.show(owner, bounds.getMinX() - 8, bounds.getMaxY() + 4);
	}

	/**
	 * A field's label: its human readable name, with the property itself as
	 * tooltip.
	 */
	private static Label fieldLabel(FormField field) {
		Label label = new Label(field.label() + (field.isRequired() ? " *" : ""));
		label.setId(id("label", field.name()));
		label.setTooltip(new Tooltip(field.name()));
		GridPane.setValignment(label, VPos.TOP);
		label.setPadding(new Insets(4, 0, 0, 0));
		return label;
	}

	/**
	 * The label of a property of the entity shown: as its field, or else from
	 * the property itself.
	 */
	/**
	 * Set the tiles of the map shown for places.
	 */
	public void setMapTiles(MapTiles mapTiles) {
		this.mapTiles = Objects.requireNonNull(mapTiles);
	}

	/**
	 * Set how to ask the user for a place in GeoNames, given a name to start
	 * from; empty if they cancel.
	 */
	public void setFindPlace(Function<String, Optional<GeoNames.Place>> findPlace) {
		this.findPlace = Objects.requireNonNull(findPlace);
	}

	/**
	 * Set how to ask the user for a work by DOI, given a DOI or title to
	 * start from; empty if they cancel.
	 */
	public void setFindWork(Function<String, Optional<DOI.Work>> findWork) {
		this.findWork = Objects.requireNonNull(findWork);
	}

	/**
	 * Set how to ask the user for a person in ORCID, given a name to start
	 * from; empty if they cancel.
	 */
	public void setFindPerson(Function<String, Optional<ORCID.Person>> findPerson) {
		this.findPerson = Objects.requireNonNull(findPerson);
	}

	/**
	 * Set how to ask the user for an organisation in ROR, and which of its
	 * names to write, given a name to start from; empty if they cancel.
	 */
	void setFindOrganization(Function<String, Optional<OrganizationFinder.Chosen>> findOrganization) {
		this.findOrganization = Objects.requireNonNull(findOrganization);
	}

	/**
	 * Set how to ask the user for a file format of PRONOM, given what to
	 * search for first; empty if they cancel.
	 */
	public void setFindFormat(Function<String, Optional<PRONOMFormats.Format>> findFormat) {
		this.findFormat = Objects.requireNonNull(findFormat);
	}

	/**
	 * Set how to ask the user for a licence of the SPDX License List; empty if
	 * they cancel.
	 */
	public void setFindLicense(Supplier<Optional<SPDXLicenses.License>> findLicense) {
		this.findLicense = Objects.requireNonNull(findLicense);
	}

	/**
	 * Set how to show another entity, as the → beside a reference does.
	 */
	public void setShow(Consumer<Entity> show) {
		this.show = Objects.requireNonNull(show);
	}

	/**
	 * Set where an @id leads, for the ↗ beside it, e.g. a web address or a
	 * file beside the crate.
	 */
	public void setAddress(Function<String, Optional<String>> address) {
		this.address = Objects.requireNonNull(address);
	}

	/**
	 * Set how to open web addresses, such as the definitions of properties.
	 */
	public void setBrowse(Consumer<String> browse) {
		this.browse = Objects.requireNonNull(browse);
	}

	/**
	 * The entity being edited.
	 */
	public Entity getEntity() {
		return entity;
	}

	/**
	 * The property a node of the form edits, e.g. the focused one, if any.
	 */
	public static Optional<String> propertyOf(Node node) {
		for (Node n = node; n != null; n = n.getParent()) {
			if (n.getProperties().get(PROPERTY) instanceof String property) {
				return Optional.of(property);
			}
		}
		return Optional.empty();
	}

	/**
	 * Focus the field of a property, if the form shows it, e.g. to show the
	 * place of a change undone.
	 *
	 * @return Whether it was found
	 */
	public boolean focusProperty(String property) {
		for (String id : List.of(id("header", property), id("headerValue", property) + "-0",
				id("value", property) + "-0")) {
			Node field = lookup("#" + id);
			if (field != null) {
				field.requestFocus();
				return true;
			}
		}
		return false;
	}

	/**
	 * What to do after a change that is a step of its own, e.g. an undo
	 * point after changing the entity's types.
	 */
	public void setOnStep(Runnable onStep) {
		this.onStep = Objects.requireNonNull(onStep);
	}

	/**
	 * A small note under a property schema.org has retired.
	 */
	private Optional<Label> retiredNote(String property) {
		return retired(property).map(note -> {
			Label label = new Label("\u2691 " + note);
			label.setId(id("retired", property));
			label.setWrapText(true);
			label.getStyleClass().add("warning-text");
			label.setStyle("-fx-font-size: 0.9em;");
			return label;
		});
	}

	/**
	 * A note that schema.org has retired the property, e.g. "Retired by
	 * schema.org: use Encoding format instead" for <code>fileFormat</code>.
	 */
	private Optional<String> retired(String property) {
		return terms.propertyDef(property).filter(schema::isSuperseded)
			.map(p -> schema.supersededBy(p).map(schema.getProperties()::get).map(terms::name)
				.map(replacement -> "Retired by schema.org: use " + label(replacement) + " instead")
				.orElse("Retired by schema.org"));
	}

	public String label(String property) {
		return labels.getOrDefault(property, Labels.fromTerm(property));
	}

	/**
	 * Whether a property takes URLs (its range includes schema.org's URL),
	 * by the field of the entity shown, else by schema.org; empty for
	 * properties neither knows.
	 */
	public Optional<Boolean> takesUrl(String property) {
		List<ClassDef> range = ranges.get(property);
		if (range == null) {
			range = terms.propertyDef(property).map(PropertyDef::getRangeIncludes).orElse(null);
		}
		return Optional.ofNullable(range)
				.map(r -> r.stream().anyMatch(c -> URL.equals(c.getID())));
	}

	/**
	 * A text field for the first value of name or description, which must
	 * be text: no more values, links or new entities, which are in its group.
	 */
	private Node headerEditor(FormField field) {
		TextInputControl text;
		if (field.name().equals("description")) {
			TextArea area = new TextArea();
			area.setWrapText(true);
			area.setPrefRowCount(3);
			// Tab moves on, as from the other fields, rather than typing a tab
			area.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
				if (e.getCode() == KeyCode.TAB && !e.isControlDown()) {
					e.consume();
					area.requestFocusTraversal(e.isShiftDown() ? TraversalDirection.PREVIOUS : TraversalDirection.NEXT);
				}
			});
			text = area;
		} else {
			text = new TextField();
		}
		text.setId(id("header", field.name()));
		EntityClipboard.guard(text, false);
		text.getProperties().put(PROPERTY, field.name());
		text.setPromptText("Text");
		Runnable show = () -> {
			List<JsonNode> values = entity.getAll(field.name());
			boolean editable = values.isEmpty() || values.get(0).isTextual() || isLiteral(values.get(0));
			String current = values.isEmpty() ? "" : text(values.get(0));
			if (!text.getText().equals(current)) {
				text.setText(current);
			}
			text.setEditable(editable);
			text.setTooltip(editable ? null : new Tooltip("Not text: edit it under " + field.group()));
		};
		show.run();
		text.textProperty().addListener((obs, old, typed) -> {
			List<JsonNode> values = entity.getAll(field.name());
			// Unchanged, e.g. shown again after editing in the group
			String current = values.isEmpty() ? "" : text(values.get(0));
			if (!text.isEditable() || typed.equals(current)) {
				return;
			}
			List<JsonNode> updated = new ArrayList<>(values);
			if (!updated.isEmpty()) {
				updated.remove(0);
			}
			if (!typed.isBlank()) {
				// Text in a language stays in it
				updated.add(0, !values.isEmpty() && isLiteral(values.get(0)) ? edited(values.get(0), typed)
						: JsonNodeFactory.instance.textNode(typed));
			}
			entity.setAll(field.name(), updated);
			reloadOthers(field.name(), text);
			onChange.run();
		});
		reloads.computeIfAbsent(field.name(), k -> new ArrayList<>()).add(new Reload(text, show));
		return text;
	}

	/**
	 * Show a property's values again in its other editors, after source
	 * changed them.
	 */
	private void reloadOthers(String property, Object source) {
		reloads.getOrDefault(property, List.of()).stream().filter(r -> r.source() != source)
				.forEach(r -> r.reload().run());
	}

	private static final PseudoClass INVALID = PseudoClass.getPseudoClass("invalid");

	/**
	 * The text as an ISO 8601 date (YYYY-MM-DD), if it is one.
	 */
	static Optional<String> isoDate(String text) {
		String date = text == null ? "" : text.strip();
		try {
			return Optional.of(LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE).toString());
		} catch (DateTimeParseException e) {
			return Optional.empty();
		}
	}

	/**
	 * The text as an ISO 8601 date or date and time, if it is one, as typed
	 * (stripped): a date and time, e.g. 2026-11-13T08:58:07.1382234, is kept
	 * as it is, with its time, which a date picker doesn't show.
	 */
	static Optional<String> isoDateOrTime(String text) {
		String date = text == null ? "" : text.strip();
		return isoDate(date).or(() -> Optional.of(date).filter(CrateChecks::isIsoDate));
	}

	/** The date of an ISO 8601 date or date and time (see {@link #isoDateOrTime}) */
	static Optional<LocalDate> dateOf(String text) {
		return isoDateOrTime(text).map(t -> LocalDate
				.from((t.contains("T") ? DateTimeFormatter.ISO_DATE_TIME : DateTimeFormatter.ISO_DATE).parse(t)));
	}

	private static GridPane grid() {
		GridPane grid = new GridPane();
		grid.setHgap(10);
		grid.setVgap(6);
		ColumnConstraints labels = new ColumnConstraints();
		labels.setMinWidth(160);
		ColumnConstraints controls = new ColumnConstraints();
		controls.setHgrow(Priority.ALWAYS);
		grid.getColumnConstraints().setAll(labels, controls);
		return grid;
	}

	/**
	 * Edits the values of one field: a row per value, a button to add
	 * another value (up to the field's maximum), and for references, a menu
	 * to create a new entity of the field's range and link it.
	 */
	/** How many of a field's values are shown at first, and how many more each time asked */
	static final int ROWS = 20;
	static final int MORE = 100;

	private class FieldEditor {
		private final FormField field;
		private final List<Row> rows = new ArrayList<>();
		private final VBox rowsBox = new VBox(4);
		private final Button addValue = iconButton("+", FluentUiRegularAL.ADD_16);
		private final VBox node;
		/** Shown under @id rather than in the field's group, with ids of its own */
		private final boolean header;
		/**
		 * Values not shown as rows (yet), as there are many, e.g. a root's
		 * thousands of parts: kept as they are, after those shown
		 */
		private final List<JsonNode> hidden = new ArrayList<>();
		private final Button showMore = new Button();

		/**
		 * A value row: its control, how to get the text typed in it, and the
		 * value it shows, if any, kept as it is while its text is (e.g. one
		 * of a language, or an object the form has no field for)
		 */
		private record Row(HBox node, Supplier<String> text, JsonNode original) {
			/** The value as typed: the one shown if unchanged, a literal keeping its language or datatype */
			Optional<JsonNode> value(FormField field) {
				String typed = text.get();
				if (original != null && typed.equals(EntityEditor.text(original))) {
					return Optional.of(original);
				}
				if (original != null && isLiteral(original) && !typed.isBlank()) {
					return Optional.of(edited(original, typed));
				}
				return EntityEditor.value(field, typed);
			}
		}

		FieldEditor(FormField field) {
			this(field, false);
		}

		FieldEditor(FormField field, boolean header) {
			this.field = field;
			this.header = header;
			showValues();
			if (HEADER.contains(field.name()) || headerLinks.contains(field.name())) {
				reloads.computeIfAbsent(field.name(), k -> new ArrayList<>()).add(new Reload(this, () -> {
					rows.clear();
					rowsBox.getChildren().clear();
					hidden.clear();
					showValues();
				}));
			}
			showMore.setId(id(prefix("more"), field.name()));
			showMore.setOnAction(e -> showMore());
			addValue.setId(id(prefix("add"), field.name()));
			addValue.setTooltip(new Tooltip("Add another value"));
			addValue.setOnAction(e -> addRow(""));
			HBox actions = new HBox(4, addValue);
			List<ClassDef> entityTypes = field.range().stream().filter(c -> !schema.isDataType(c)).toList();
			if (!entityTypes.isEmpty()) {
				MenuButton create = new MenuButton("New");
				create.setId(id(prefix("new"), field.name()));
				create.setTooltip(new Tooltip("Create a new entity and link it"));
				for (ClassDef type : entityTypes) {
					MenuItem item = new MenuItem(terms.name(type));
					item.setOnAction(e -> link(newEntity.apply(terms.name(type)).getId()));
					create.getItems().add(item);
				}
				if (WORK_FIELDS.contains(field.name())) {
					MenuItem fromDoi = new MenuItem("Work by DOI…");
					fromDoi.setId(id(prefix("newDoi"), field.name()));
					fromDoi.setOnAction(e -> findWork.apply("").ifPresent(this::linkWork));
					create.getItems().add(0, fromDoi);
				}
				if (entityTypes.stream().anyMatch(c -> c.getID().equals(PERSON))) {
					MenuItem fromOrcid = new MenuItem("Person from ORCID…");
					fromOrcid.setId(id(prefix("newOrcid"), field.name()));
					fromOrcid.setOnAction(e -> findPerson.apply("").ifPresent(this::linkPerson));
					create.getItems().add(fromOrcid);
				}
				if (entityTypes.stream().anyMatch(c -> c.getID().equals(ORGANIZATION))) {
					MenuItem fromRor = new MenuItem("Organization from ROR…");
					fromRor.setId(id(prefix("newRor"), field.name()));
					fromRor.setOnAction(e -> findOrganization.apply("").ifPresent(this::linkOrganization));
					create.getItems().add(fromRor);
				}
				if (field.name().equals("encodingFormat")) {
					MenuItem fromPronom = new MenuItem("Format from PRONOM…");
					fromPronom.setId(id(prefix("newPronom"), field.name()));
					fromPronom.setOnAction(e -> findFormat.apply(formatQuery()).ifPresent(this::linkFormat));
					create.getItems().add(0, fromPronom);
				}
				if (field.name().equals("license")) {
					MenuItem fromSpdx = new MenuItem("Licence from SPDX…");
					fromSpdx.setId(id(prefix("newSpdx"), field.name()));
					fromSpdx.setOnAction(e -> findLicense.get().ifPresent(this::linkLicense));
					create.getItems().add(0, fromSpdx);
				}
				if (entityTypes.stream().anyMatch(c -> c.getID().equals(PLACE))) {
					MenuItem fromGeoNames = new MenuItem("Place from GeoNames…");
					fromGeoNames.setId(id(prefix("newGeoNames"), field.name()));
					fromGeoNames.setOnAction(e -> findPlace.apply("").ifPresent(this::linkPlace));
					create.getItems().add(fromGeoNames);
				}
				actions.getChildren().add(create);
			}
			node = new VBox(4, rowsBox, showMore, actions);
			node.setId(id(prefix("field"), field.name()));
		}

		Node node() {
			return node;
		}

		/**
		 * A prefix of node ids, e.g. value, or headerValue under @id.
		 */
		private String prefix(String prefix) {
			return header ? "header" + Character.toUpperCase(prefix.charAt(0)) + prefix.substring(1) : prefix;
		}

		/** The values, the first {@value #ROWS} as rows, the others hidden until asked for */
		private void showValues() {
			List<JsonNode> values = entity.getAll(field.name());
			if (values.isEmpty()) {
				addRow("");
			} else {
				values.stream().limit(ROWS).forEach(this::addRow);
				hidden.addAll(values.subList(Math.min(ROWS, values.size()), values.size()));
			}
			showMoreButton();
		}

		/** Show {@value #MORE} more of the values hidden */
		private void showMore() {
			List<JsonNode> next = List.copyOf(hidden.subList(0, Math.min(MORE, hidden.size())));
			hidden.subList(0, next.size()).clear();
			next.forEach(this::addRow);
			showMoreButton();
		}

		private void showMoreButton() {
			showMore.setText("Show " + Math.min(MORE, hidden.size()) + " more of " + hidden.size()
					+ (hidden.size() == 1 ? " value" : " values"));
			showMore.setVisible(!hidden.isEmpty());
			showMore.setManaged(showMore.isVisible());
		}

		private boolean full() {
			return field.maxCount().isPresent() && rows.size() + hidden.size() >= field.maxCount().getAsInt();
		}

		private void linkPlace(GeoNames.Place found) {
			link(addPlace(found));
		}

		private void linkWork(DOI.Work found) {
			link(addWork(found));
		}

		private void linkPerson(ORCID.Person found) {
			link(addPerson(found));
		}

		private void linkOrganization(OrganizationFinder.Chosen found) {
			link(addOrganization(found));
		}

		/**
		 * What to look a file's format up by: its media type, if it has one,
		 * else the extension of its <code>@id</code>, e.g. <code>.csv</code>.
		 */
		private String formatQuery() {
			Optional<String> mediaType = entity.getAll("encodingFormat").stream().filter(JsonNode::isTextual)
					.map(JsonNode::asText).findFirst();
			if (mediaType.isPresent()) {
				return mediaType.get();
			}
			String id = entity.getId().replaceAll("[?#].*", "");
			int dot = id.lastIndexOf('.');
			return dot > id.lastIndexOf('/') && dot < id.length() - 1 ? id.substring(dot) : "";
		}

		/**
		 * Add the format chosen from PRONOM to the file, and its media type if
		 * the file has none.
		 */
		private void linkFormat(PRONOMFormats.Format format) {
			addFormat(format);
			PRONOMFormats.addTo(entity, format);
			onChange.run();
			showForm();
		}

		private void linkLicense(SPDXLicenses.License license) {
			link(addLicense(license));
		}

		/**
		 * Link an entity: in the first empty row, or a new row.
		 */
		private void link(String id) {
			Optional<Row> empty = rows.stream().filter(r -> r.text().get().isBlank()).findFirst();
			if (empty.isPresent()) {
				((ComboBox<?>) empty.get().node().getChildren().get(0)).getEditor().setText(id);
			} else if (!full()) {
				addRow(id);
				update();
			}
		}

		private void addRow(String current) {
			addRow(current, rows.size());
		}

		/** A row showing a value of the entity's */
		private void addRow(JsonNode value) {
			addRow(text(value), rows.size(), value);
		}

		private void addRow(String current, int position) {
			addRow(current, position, null);
		}

		/**
		 * Add a row for a value at this position among the rows: the text
		 * shown, and the value it shows, if any.
		 */
		private void addRow(String current, int position, JsonNode original) {
			String rangeNames = field.range().stream().map(terms::name).collect(Collectors.joining(" or "));
			Control control;
			Supplier<String> text;
			switch (field.kind()) {
			case BOOLEAN -> {
				ComboBox<String> combo = new ComboBox<>(FXCollections.observableArrayList("", "true", "false"));
				combo.setValue(current);
				combo.valueProperty().addListener((obs, old, v) -> update());
				control = combo;
				text = combo::getValue;
			}
			case DATE -> {
				DatePicker picker = isoDatePicker(current);
				EntityClipboard.guard(picker.getEditor(), false);
				control = picker;
				// Only valid ISO 8601 dates, or dates and times, are stored
				text = () -> isoDateOrTime(picker.getEditor().getText()).orElse("");
			}
			case REFERENCE, TEXT_OR_REFERENCE -> {
				control = referenceCombo(field, rangeNames, current);
				// An entity copied pastes as its @id, linking it
				EntityClipboard.guard(((ComboBox<?>) control).getEditor(), true);
				text = ((ComboBox<?>) control).getEditor()::getText;
			}
			default -> {
				TextField textField = new TextField(current);
				EntityClipboard.guard(textField, false);
				textField.setPromptText(rangeNames);
				textField.textProperty().addListener((obs, old, v) -> update());
				control = textField;
				text = textField::getText;
			}
			}
			control.setMaxWidth(Double.MAX_VALUE);
			control.setId(id(prefix("value"), field.name()) + "-" + rows.size());
			control.getProperties().put(PROPERTY, field.name());
			HBox.setHgrow(control, Priority.ALWAYS);
			boolean several = field.maxCount().orElse(Integer.MAX_VALUE) > 1;
			Button remove = layout.rowButtons() ? iconButton("\u2212", FluentUiRegularAL.DISMISS_16)
					: iconButton("×", FluentUiRegularAL.DISMISS_16);
			remove.setTooltip(new Tooltip("Remove this value"));
			HBox rowNode = new HBox(4, control, remove);
			if (control instanceof ComboBox<?> combo && combo.isEditable()) {
				// → shows the entity the reference links to
				Button open = iconButton("→", FluentUiRegularAL.ARROW_FORWARD_16);
				open.setId(id(prefix("open"), field.name()) + "-" + rows.size());
				Runnable updateOpen = () -> {
					Optional<Entity> linked = crateEntity(combo.getEditor().getText().strip());
					open.setDisable(linked.isEmpty());
					open.setTooltip(new Tooltip(linked.map(l -> "Show " + l.getLabel()).orElse("Not an entity of the crate")));
				};
				updateOpen.run();
				combo.getEditor().textProperty().addListener((obs, old, v) -> updateOpen.run());
				open.setOnAction(e -> crateEntity(combo.getEditor().getText().strip()).ifPresent(show));
				rowNode.getChildren().add(1, open);
			}
			literalTag(original).ifPresent(tag -> rowNode.getChildren().add(1, tag));
			rowNode.setAlignment(Pos.CENTER_LEFT);
			Row row = new Row(rowNode, text, original);
			remove.setOnAction(e -> {
				rows.remove(row);
				rowsBox.getChildren().remove(rowNode);
				if (rows.isEmpty()) {
					addRow("", 0);
				}
				update();
			});
			if (layout.rowButtons()) {
				remove.getStyleClass().add("row-button");
				if (several) {
					// + adds a value below this one
					Button add = iconButton("+", FluentUiRegularAL.ADD_16);
					add.getStyleClass().add("row-button");
					add.setId(id(prefix("add"), field.name()) + "-" + rows.size());
					add.setTooltip(new Tooltip("Add another value"));
					add.disableProperty().bind(addValue.disableProperty());
					add.setOnAction(e -> addRow("", rows.indexOf(row) + 1));
					rowNode.getChildren().add(add);
				}
			}
			rows.add(position, row);
			rowsBox.getChildren().add(position, rowNode);
			addValue.setDisable(full());
			// A single value field needs no button to add more, nor one below
			// the rows when each has its own
			addValue.setVisible(several && !layout.rowButtons());
			addValue.setManaged(addValue.isVisible());
		}

		/**
		 * A date picker showing and reading ISO 8601 dates (YYYY-MM-DD),
		 * whatever the locale's date format; invalid text is marked and not
		 * stored. A date and time is kept as typed, with its time, until
		 * another date is chosen.
		 */
		private DatePicker isoDatePicker(String current) {
			DatePicker picker = new DatePicker();
			picker.setPromptText("YYYY-MM-DD");
			picker.setConverter(new StringConverter<>() {
				@Override
				public String toString(LocalDate date) {
					if (date == null) {
						return "";
					}
					// The date and time typed, while the date is still its
					String typed = picker.getEditor().getText();
					return dateOf(typed).filter(date::equals).isPresent() ? typed.strip() : date.toString();
				}

				@Override
				public LocalDate fromString(String text) {
					return dateOf(text).orElse(null);
				}
			});
			picker.getEditor().setText(current);
			dateOf(current).ifPresent(picker::setValue);
			Tooltip invalid = new Tooltip("Not an ISO 8601 date: use YYYY-MM-DD, e.g. " + LocalDate.now()
					+ ", or a date and time, e.g. " + LocalDate.now() + "T12:00:00Z");
			picker.getEditor().textProperty().addListener((obs, old, typed) -> {
				boolean valid = typed.isBlank() || isoDateOrTime(typed).isPresent();
				picker.getEditor().pseudoClassStateChanged(INVALID, !valid);
				picker.getEditor().setStyle(valid ? "" : "-fx-border-color: red;");
				// The editor's tooltip is bound to the picker's
				picker.setTooltip(valid ? null : invalid);
				update();
			});
			// A date chosen in the calendar, as ISO 8601 text
			picker.valueProperty().addListener((obs, old, date) -> {
				if (date != null && !dateOf(picker.getEditor().getText()).equals(Optional.of(date))) {
					picker.getEditor().setText(date.toString());
				}
			});
			return picker;
		}

		/**
		 * An editable drop-down of the crate's entities fitting the field's
		 * range (like Crate-O), and the members of the schema.org
		 * Enumerations in its range (e.g. actionStatus's
		 * CompletedActionStatus), as if they were entities of the crate;
		 * filtered by @id and name while typing. Other values may still be
		 * typed, as an enumeration may be extended.
		 */
		private ComboBox<String> referenceCombo(FormField field, String rangeNames, String current) {
			// The entities it may link to, by @id: only once opened or typed
			// in, as a crate may have thousands, and a combo box lays out a
			// cell for each item to size itself
			Map<String, Entity> candidates = new LinkedHashMap<>();
			// The Enumerations' members, by their IRIs, with the Enumeration's name
			Map<String, String> members = new LinkedHashMap<>();
			ObservableList<String> ids = FXCollections.observableArrayList();
			Runnable offer = () -> {
				if (!candidates.isEmpty() || !ids.isEmpty()) {
					return;
				}
				List<ClassDef> entityRange = field.range().stream().filter(c -> !schema.isDataType(c)).toList();
				crateEntities.get().stream().filter(e -> e != entity)
						.filter(e -> entityRange.stream().anyMatch(range -> entityTypes.isA(e.getTypes(), range)))
						.forEach(e -> candidates.put(e.getId(), e));
				entityRange.stream().filter(schema::isEnumeration).forEach(range -> schema.members(range).stream()
						.map(URI::toString).filter(m -> !candidates.containsKey(m))
						.forEach(m -> members.putIfAbsent(m, terms.name(range))));
				ids.setAll(candidates.keySet());
				ids.addAll(members.keySet());
			};
			// An entity's name, or a member's (the end of its IRI)
			Function<String, String> label = id -> candidates.containsKey(id) ? candidates.get(id).getLabel()
					: id.substring(id.lastIndexOf('/') + 1);
			FilteredList<String> suggestions = new FilteredList<>(ids);
			ComboBox<String> combo = new ComboBox<>(suggestions);
			combo.setOnShowing(e -> offer.run());
			combo.setEditable(true);
			combo.setPromptText(field.kind() == ValueKind.REFERENCE ? "@id of " + rangeNames
					: rangeNames + " (text, or @id of an entity)");
			// Show the entity's name and type, not just its @id
			combo.setCellFactory(view -> new ListCell<>() {
				@Override
				protected void updateItem(String id, boolean empty) {
					super.updateItem(id, empty);
					Entity e = empty || id == null ? null : candidates.get(id);
					String member = empty || id == null ? null : members.get(id);
					setText(e != null
							? (e.getLabel().equals(id) ? id : e.getLabel() + "  " + id) + "  ("
									+ String.join(", ", e.getTypes()) + ")"
							: member != null ? label.apply(id) + "  " + id + "  (" + member + ")"
							: id);
				}
			});
			combo.getEditor().setText(current);
			combo.getEditor().textProperty().addListener((obs, old, typed) -> {
				update();
				if (!combo.getEditor().isFocused()) {
					// Set by choosing from the list or linking, not typed
					return;
				}
				String query = typed.strip().toLowerCase(Locale.ROOT);
				// Changing the list while the editor is being updated would reset it
				Platform.runLater(() -> {
					offer.run();
					suggestions.setPredicate(id -> query.isEmpty() || id.toLowerCase(Locale.ROOT).contains(query)
							|| label.apply(id).toLowerCase(Locale.ROOT).contains(query));
					if (suggestions.isEmpty()) {
						combo.hide();
					} else if (!combo.isShowing()) {
						combo.show();
					}
				});
			});
			if (WORK_FIELDS.contains(field.name())) {
				lookUpTypedDoi(combo, () -> {
					offer.run();
					return candidates.keySet();
				});
			}
			return combo;
		}

		/**
		 * A DOI typed or pasted into a citation, in any of its forms, once
		 * confirmed (Enter, or leaving the field): written as its
		 * <code>https://doi.org/</code> link, to the crate's entity for it if
		 * it has one, else looked up, to describe the work if the user
		 * chooses it. Each DOI is asked about once.
		 */
		private void lookUpTypedDoi(ComboBox<String> combo, Supplier<Set<String>> entityIds) {
			Set<String> asked = new HashSet<>();
			Runnable lookUp = () -> {
				String typed = combo.getEditor().getText().strip();
				Optional<String> doi = DOI.doiOf(typed);
				if (doi.isEmpty() || entityIds.get().contains(typed)) {
					return;
				}
				String iri = DOI.iri(doi.get());
				Optional<Entity> existing = crateEntities.get().stream()
						.filter(e -> e.getId().equalsIgnoreCase(iri)).findFirst();
				if (existing.isPresent()) {
					combo.getEditor().setText(existing.get().getId());
					return;
				}
				if (!typed.equals(iri)) {
					combo.getEditor().setText(iri);
				}
				if (asked.add(iri.toLowerCase(Locale.ROOT))) {
					// After the field is left: the dialog takes the focus
					Platform.runLater(() -> findWork.apply(doi.get()).ifPresent(found -> {
						if (crateEntities.get().stream().noneMatch(e -> e.getId().equalsIgnoreCase(iri))) {
							Entity work = newEntityWithId(found.type(), iri);
							DOI.describe(work, found, crateEntities.get(), EntityEditor.this::newEntityWithId);
							onChange.run();
						}
					}));
				}
			};
			combo.getEditor().addEventHandler(ActionEvent.ACTION, e -> lookUp.run());
			combo.getEditor().focusedProperty().addListener((obs, was, focused) -> {
				if (!focused) {
					lookUp.run();
				}
			});
		}

		/**
		 * Set all the field's values on the entity, skipping empty rows.
		 */
		private void update() {
			List<JsonNode> values = new ArrayList<>(rows.stream().map(r -> r.value(field))
					.flatMap(Optional::stream).toList());
			values.addAll(hidden);
			entity.setAll(field.name(), values);
			addValue.setDisable(full());
			reloadOthers(field.name(), this);
			onChange.run();
		}
	}

	/**
	 * Text to show for a JSON-LD value.
	 */
	private static String text(JsonNode value) {
		if (value.isValueNode()) {
			return value.asText();
		}
		if (isLiteral(value)) {
			return value.get("@value").asText();
		}
		if (value.isObject() && value.size() == 1 && value.has("@id")) {
			return value.get("@id").asText();
		}
		return value.toString();
	}

	/**
	 * Whether a value is a JSON-LD literal object, e.g. text in a language,
	 * <code>{"@value": "Hei", "@language": "no"}</code>, or of a datatype
	 */
	static boolean isLiteral(JsonNode value) {
		return value.isObject() && value.path("@value").isValueNode() && !value.path("@value").isNull();
	}

	/** A literal with the text typed, keeping its language or datatype */
	static JsonNode edited(JsonNode literal, String typed) {
		return ((ObjectNode) literal.deepCopy()).put("@value", typed);
	}

	/**
	 * Beside a literal of a language or datatype, which it keeps when its
	 * text is edited: e.g. "no", or "xsd:date"
	 */
	private static Optional<Label> literalTag(JsonNode value) {
		if (value == null || !isLiteral(value) || !(value.has("@language") || value.has("@type"))) {
			return Optional.empty();
		}
		String language = value.path("@language").asText("");
		String type = value.path("@type").asText("");
		Label tag = new Label(!language.isEmpty() ? language : type.replaceFirst("^.*[#/]", ""));
		tag.getStyleClass().add("dim-text");
		tag.setTooltip(new Tooltip(!language.isEmpty() ? "In the language " + language + ", kept when edited"
				: "Of the datatype " + type + ", kept when edited"));
		return Optional.of(tag);
	}

	/**
	 * The JSON-LD value of a field from the text typed, if any.
	 */
	private static Optional<JsonNode> value(FormField field, String text) {
		JsonNodeFactory json = JsonNodeFactory.instance;
		text = text == null ? "" : text.strip();
		if (text.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(switch (field.kind()) {
		case BOOLEAN -> json.booleanNode(Boolean.parseBoolean(text));
		case NUMBER -> number(text);
		case REFERENCE -> reference(text);
		case TEXT_OR_REFERENCE -> looksLikeId(text) ? reference(text) : json.textNode(text);
		default -> json.textNode(text);
		});
	}

	private static JsonNode number(String text) {
		try {
			return JsonNodeFactory.instance.numberNode(Long.parseLong(text));
		} catch (NumberFormatException notLong) {
			try {
				return JsonNodeFactory.instance.numberNode(Double.parseDouble(text));
			} catch (NumberFormatException notNumber) {
				// Keep as text rather than losing it
				return JsonNodeFactory.instance.textNode(text);
			}
		}
	}

	private static JsonNode reference(String id) {
		return JsonNodeFactory.instance.objectNode().put("@id", id);
	}

	/**
	 * Whether text in a field that takes either text or entities is an
	 * identifier: an absolute URI, or a local reference like <code>#person</code>
	 * or <code>./data/</code>.
	 */
	private static boolean looksLikeId(String text) {
		if (text.startsWith("#") || text.startsWith("./") || text.startsWith("../")) {
			return true;
		}
		try {
			return new URI(text).isAbsolute();
		} catch (URISyntaxException e) {
			return false;
		}
	}

	/**
	 * A node id from a property or type name, for tests and styling; CSS ids
	 * can't contain e.g. the colon of <code>ldac:Speaker</code>.
	 */
	static String id(String prefix, String name) {
		return prefix + "-" + name.replaceAll("[^A-Za-z0-9_-]", "_");
	}

	static Tooltip tooltip(String text) {
		Tooltip tooltip = new Tooltip(text);
		tooltip.setWrapText(true);
		tooltip.setMaxWidth(500);
		return tooltip;
	}
}
