/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.report.projectinfo;

import javax.inject.Inject;

import java.net.URL;

import com.meterware.httpunit.GetMethodWebRequest;
import com.meterware.httpunit.TextBlock;
import com.meterware.httpunit.WebConversation;
import com.meterware.httpunit.WebRequest;
import com.meterware.httpunit.WebResponse;
import com.meterware.httpunit.WebTable;
import org.apache.maven.api.plugin.testing.Basedir;
import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.project.DefaultProjectBuildingRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.apache.maven.api.plugin.testing.MojoExtension.getTestFile;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

/**
 * @author Nick Stolwijk
 * @version $Id$
 * @since 2.1
 */
@MojoTest(realRepositorySession = true)
@Basedir("/plugin-configs")
class DependencyManagementReportTest extends AbstractProjectInfoTest {

    @Inject
    private MavenSession mavenSession;

    /**
     * WebConversation object
     */
    private static final WebConversation WEB_CONVERSATION = new WebConversation();

    @BeforeEach
    void setup() throws Exception {
        DefaultProjectBuildingRequest pbr = spy(new DefaultProjectBuildingRequest());
        doAnswer(__ -> mavenSession.getRepositorySession()).when(pbr).getRepositorySession();
        when(mavenSession.getProjectBuildingRequest()).thenReturn(pbr);
        readMavenProjectModel(mavenProject, "dependency-management-plugin-config.xml");
    }

    @Test
    @InjectMojo(goal = "dependency-management", pom = "dependency-management-plugin-config.xml")
    void inheritedDependencyManagementIsSkippedOutsideTheExecutionRoot(DependencyManagementReport mojo)
            throws Exception {
        // the module's own POM has no <dependencyManagement>: it only inherits one
        mavenProject.setOriginalModel(mavenProject.getModel().clone());
        mavenProject.getOriginalModel().setDependencyManagement(null);
        assertFalse(mojo.canGenerateReport());
    }

    /**
     * Test report
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "dependency-management", pom = "dependency-management-plugin-config.xml")
    void testReport(DependencyManagementReport mojo) throws Exception {
        mojo.execute();

        URL reportURL = getTestFile("target/dependency-management/dependency-management.html")
                .toURI()
                .toURL();
        assertNotNull(reportURL);

        // HTTPUnit
        WebRequest request = new GetMethodWebRequest(reportURL.toString());
        WebResponse response = WEB_CONVERSATION.getResponse(request);

        // Basic HTML tests
        assertTrue(response.isHTML());
        assertTrue(response.getContentLength() > 0);

        // Test the Page title
        String expectedTitle =
                prepareTitle("dependency management project info", getString("report.dependency-management.title"));
        assertEquals(expectedTitle, response.getTitle());

        // Test the tables
        WebTable[] webTables = response.getTables();
        assertEquals(1, webTables.length);

        assertEquals(5, webTables[0].getColumnCount());
        assertEquals(
                webTables[0].getRowCount(),
                1 + mavenProject.getDependencyManagement().getDependencies().size());

        // Test the texts
        TextBlock[] textBlocks = response.getTextBlocks();
        assertEquals(getString("report.dependency-management.title"), textBlocks[1].getText());
        assertEquals("test", textBlocks[2].getText());
    }
}
