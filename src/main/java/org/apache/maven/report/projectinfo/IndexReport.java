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

import java.io.File;
import java.util.List;
import java.util.Locale;

import org.apache.maven.doxia.sink.Sink;
import org.apache.maven.doxia.tools.SiteTool;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.project.MavenProject;
import org.apache.maven.project.ProjectBuilder;
import org.apache.maven.project.ProjectBuildingRequest;
import org.codehaus.plexus.i18n.I18N;
import org.eclipse.aether.RepositorySystem;

/**
 * Generates the "About" page: project description, modules, summary and Maven coordinates.
 * It is written to {@code index.html}, or to {@code about.html} when the site sources have their own index page.
 *
 * @author <a href="mailto:brett@apache.org">Brett Porter </a>
 * @author <a href="mailto:vincent.siveton@gmail.com">Vincent Siveton </a>
 * @since 2.0
 */
@Mojo(name = "index")
public class IndexReport extends AbstractProjectInfoReport {

    @Inject
    public IndexReport(RepositorySystem repositorySystem, I18N i18n, ProjectBuilder projectBuilder) {
        super(repositorySystem, i18n, projectBuilder);
    }
    // ----------------------------------------------------------------------
    // Public methods
    // ----------------------------------------------------------------------

    @Override
    public String getName(Locale locale) {
        return getI18nString(locale, "title");
    }

    @Override
    public String getDescription(Locale locale) {
        String desc;
        if (project.getDescription() != null) {
            // TODO How to handle i18n?
            desc = project.getDescription();
        } else {
            return getI18nString(locale, "nodescription");
        }
        return desc;
    }

    @Override
    public void executeReport(Locale locale) {
        ProjectIndexRenderer r = new ProjectIndexRenderer(
                project,
                getReactorProjects(),
                projectBuilder,
                getSession().getProjectBuildingRequest(),
                getName(locale),
                getDescription(locale),
                getSink(),
                getI18N(locale),
                locale,
                getLog(),
                siteTool);

        r.render();
    }

    /**
     * @deprecated use {@link #getOutputPath()} instead
     */
    @Override
    @Deprecated
    public String getOutputName() {
        return getOutputPath();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getOutputPath() {
        return hasOwnIndexPage() ? "about" : "index";
    }

    /**
     * A hand-written index page in the site sources takes {@code index.html}: "About" must not collide with it.
     * shortcut: checks the default locale only (not {@code src/site/<locale>/} nor generated-site), extend if needed.
     */
    private boolean hasOwnIndexPage() {
        File[] dirs = siteDirectory == null ? null : siteDirectory.listFiles(File::isDirectory);
        if (dirs == null) {
            return false;
        }
        for (File dir : dirs) {
            String[] index = "resources".equals(dir.getName())
                    ? dir.list((d, name) -> name.equals("index.html"))
                    : dir.list((d, name) -> name.startsWith("index."));
            if (index != null && index.length > 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected String getI18Nsection() {
        return "index";
    }

    // ----------------------------------------------------------------------
    // Private
    // ----------------------------------------------------------------------

    /**
     * Internal renderer class
     */
    private static class ProjectIndexRenderer extends ModulesReport.ModulesRenderer {
        private final String title;

        private final String description;

        private boolean modules = false;

        ProjectIndexRenderer(
                MavenProject project,
                List<MavenProject> reactorProjects,
                ProjectBuilder projectBuilder,
                ProjectBuildingRequest buildingRequest,
                String title,
                String description,
                Sink sink,
                I18N i18n,
                Locale locale,
                Log log,
                SiteTool siteTool) {
            super(sink, project, reactorProjects, projectBuilder, buildingRequest, i18n, locale, log, siteTool);

            this.title = title;

            this.description = description;
        }

        @Override
        public String getTitle() {
            return modules ? super.getTitle() : title;
        }

        /**
         * Links the parent's site: relative when the parent is built in this reactor, its own URL otherwise.
         */
        private void renderParentLink() {
            MavenProject parent = project.getParent();
            if (parent == null) {
                return;
            }
            String name = parent.getName() == null ? parent.getArtifactId() : parent.getName();
            String href = reactorProjects != null && reactorProjects.contains(parent)
                    ? getRelativeLink(getDistMgmntSiteUrl(project), getDistMgmntSiteUrl(parent), "..")
                    : parent.getUrl();

            sink.paragraph();
            text(getI18nString("index", "parent") + ": ");
            if (href == null || href.isEmpty()) {
                text(name);
            } else {
                link(href, name);
            }
            sink.paragraph_();
        }

        @Override
        protected void renderBody() {
            startSection(title.trim() + " " + project.getName());

            paragraph(description);

            renderParentLink();

            if (!project.getModel().getModules().isEmpty()) {
                modules = true;
                super.renderBody();
            }

            endSection();

            // the former "summary" and "dependency-info" pages, as sections of this one
            new SummaryReport.ProjectSummaryRenderer(sink, project, i18n, locale).renderBody();
            new DependencyInformationReport.DependencyInformationRenderer(
                            sink,
                            i18n,
                            locale,
                            project.getGroupId(),
                            project.getArtifactId(),
                            project.getVersion(),
                            project.getPackaging())
                    .renderBody();
        }
    }
}
