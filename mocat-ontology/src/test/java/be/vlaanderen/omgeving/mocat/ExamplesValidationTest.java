package be.vlaanderen.omgeving.mocat;

import be.vlaanderen.omgeving.rdfvalidator.RdfUtils;
import be.vlaanderen.omgeving.rdfvalidator.ValidationResult;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.rdf.model.RDFNode;
import org.apache.jena.rdf.model.Statement;
import org.apache.jena.vocabulary.DCTerms;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import scala.collection.JavaConverters;

import java.io.File;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class ExamplesValidationTest {

    private Model ontologyModel;
    private List<File> exampleFiles;

    @BeforeAll
    void setUp() throws URISyntaxException {
        ontologyModel = ModelFactory.createDefaultModel();
        for (File f : javaFiles("ontologies")) {
            ontologyModel.add(RdfUtils.parseTurtle(f));
        }
        exampleFiles = javaFiles("examples");
    }

    private List<File> javaFiles(String classpathDir) throws URISyntaxException {
        File dir = new File(getClass().getClassLoader().getResource(classpathDir).toURI());
        return JavaConverters.seqAsJavaList(RdfUtils.listTurtleFiles(dir));
    }

    private File classpathFile(String path) throws URISyntaxException {
        return new File(getClass().getClassLoader().getResource(path).toURI());
    }

    @Test
    void examplesDirectoryContainsAtLeastOneFile() {
        assertFalse(exampleFiles.isEmpty(),
                "De examples map moet minstens één turtle bestand bevatten");
    }

    @Test
    void eachExampleFileParsesAsValidTurtle() {
        for (File file : exampleFiles) {
            Model model = RdfUtils.parseTurtle(file);
            assertTrue(model.size() > 0,
                    file.getName() + " bevat geen triples");
        }
    }

    @Test
    void eachExampleFileUsesOnlyKnownVocabulary() {
        for (File file : exampleFiles) {
            Model dataModel = RdfUtils.parseTurtle(file);
            ValidationResult result = RdfUtils.checkVocabularyUsage(dataModel, ontologyModel);
            List<String> messages = JavaConverters.seqAsJavaList(result.messages());
            assertTrue(result.valid(),
                    "Vocabulaire-overtredingen in " + file.getName() + ":\n" + String.join("\n", messages));
        }
    }

    /**
     * Opmaakregel: beschrijvingen bevatten geen harde regeleinden. Applicaties tonen een regeleinde letterlijk,
     * dus een regeleinde staat er enkel om een nieuwe paragraaf te beginnen, als een lege regel ("\n\n").
     * Geen witruimte aan het begin of einde, geen enkelvoudige regeleinden, geen meerdere lege regels.
     */
    private static final Pattern PARAGRAPH_TEXT = Pattern.compile("[^\\s](?:[^\\n]*[^\\s])?(?:\\n\\n[^\\s](?:[^\\n]*[^\\s])?)*");

    @Test
    void descriptionsContainLineBreaksOnlyBetweenParagraphs() {
        List<String> violations = new ArrayList<>();
        for (File file : exampleFiles) {
            Model model = RdfUtils.parseTurtle(file);
            for (Statement st : model.listStatements(null, DCTerms.description, (RDFNode) null).toList()) {
                if (!st.getObject().isLiteral()) continue;
                String text = st.getLiteral().getLexicalForm();
                if (!PARAGRAPH_TEXT.matcher(text).matches()) {
                    violations.add(file.getName() + ": " + st.getSubject() + " \""
                            + text.substring(0, Math.min(80, text.length())).replace("\n", "\\n") + "...\"");
                }
            }
        }
        assertTrue(violations.isEmpty(),
                "Beschrijvingen met regeleinden binnen een paragraaf (gebruik enkel \"\\n\\n\" tussen paragrafen):\n"
                        + String.join("\n", violations));
    }

    @Test
    void simulationModelContainsProvPlan() throws URISyntaxException {
        Model model = RdfUtils.parseTurtle(classpathFile("examples/Traffic-Scout-end-to-end-scenario.ttl"));
        assertTrue(
                model.listSubjectsWithProperty(RDF.type,
                        model.createResource("http://www.w3.org/ns/prov#Plan")).hasNext(),
                "simulation-model.ttl moet een prov:Plan resource bevatten");
    }

    @Test
    void dataSpecificationContainsShaclNodeShape() throws URISyntaxException {
        Model model = RdfUtils.parseTurtle(classpathFile("examples/Traffic-Scout-end-to-end-scenario.ttl"));
        assertTrue(
                model.listSubjectsWithProperty(RDF.type,
                        model.createResource("http://www.w3.org/ns/shacl#NodeShape")).hasNext(),
                "data-specification.ttl moet minstens één sh:NodeShape bevatten");
    }

    @Test
    void simulationRunContainsProvActivity() throws URISyntaxException {
        Model model = RdfUtils.parseTurtle(classpathFile("examples/Traffic-Scout-end-to-end-scenario.ttl"));
        assertTrue(
                model.listSubjectsWithProperty(RDF.type,
                        model.createResource("http://www.w3.org/ns/prov#Activity")).hasNext(),
                "simulation-run.ttl moet een prov:Activity resource bevatten");
    }

    @Test
    void datasetContainsDcatDataset() throws URISyntaxException {
        Model model = RdfUtils.parseTurtle(classpathFile("examples/Traffic-Scout-end-to-end-scenario.ttl"));
        assertTrue(
                model.listSubjectsWithProperty(RDF.type,
                        model.createResource("http://www.w3.org/ns/dcat#Dataset")).hasNext(),
                "dataset.ttl moet een dcat:Dataset resource bevatten");
    }
}
