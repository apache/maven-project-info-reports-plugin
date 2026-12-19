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
import java.io.IOException;
import java.util.Locale;

import org.apache.maven.archiver.BuildHelper;
import org.apache.maven.doxia.sink.Sink;
import org.apache.maven.model.DistributionManagement;
import org.apache.maven.model.Organization;
import org.apache.maven.model.Plugin;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.project.MavenProject;
import org.apache.maven.project.ProjectBuilder;
import org.apache.maven.reporting.MavenReportException;
import org.codehaus.plexus.i18n.I18N;
import org.codehaus.plexus.util.FileUtils;
import org.codehaus.plexus.util.xml.Xpp3Dom;
import org.eclipse.aether.RepositorySystem;

/**
 * Generates the Project Summary report.
 *
 * @author Edwin Punzalan
 * @since 2.0
 * @deprecated merged into the {@code index} report ("About" page)
 */
@Deprecated
@Mojo(name = "summary")
public class SummaryReport extends AbstractProjectInfoReport {

    @Inject
    public SummaryReport(RepositorySystem repositorySystem, I18N i18n, ProjectBuilder projectBuilder) {
        super(repositorySystem, i18n, projectBuilder);
    }

    // ----------------------------------------------------------------------
    // Public methods
    // ----------------------------------------------------------------------

    /**
     * {@inheritDoc}
     * <p>
     * Never: the "About" page ({@code index} goal) renders this content.
     *
     * @deprecated merged into the {@code index} report; will be removed in the next major version
     */
    @Override
    @Deprecated
    public boolean canGenerateReport() {
        return skipMergedIntoIndex();
    }

    @Override
    protected void executeReport(Locale locale) throws MavenReportException {
        new ProjectSummaryRenderer(getSink(), project, getI18N(locale), locale).render();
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
        return "summary";
    }

    @Override
    protected String getI18Nsection() {
        return "summary";
    }

    // ----------------------------------------------------------------------
    // Private
    // ----------------------------------------------------------------------

    /**
     * Renders the project summary; also used by the "About" page.
     */
    static class ProjectSummaryRenderer extends AbstractProjectInfoRenderer {
        private final MavenProject project;

        ProjectSummaryRenderer(Sink sink, MavenProject project, I18N i18n, Locale locale) {
            super(sink, i18n, locale);
            this.project = project;
        }

        @Override
        protected String getI18Nsection() {
            return "summary";
        }

        @Override
        protected void renderBody() {
            startSection(getTitle());

            // general information sub-section
            startSection(getI18nString("general.title"));
            startTable();
            tableHeader(new String[] {getI18nString("field"), getI18nString("value")});
            tableRow(new String[] {getI18nString("general.name"), project.getName()});
            tableRow(new String[] {getI18nString("general.description"), project.getDescription()});
            tableRowWithLink(new String[] {getI18nString("general.homepage"), project.getUrl()});
            endTable();
            endSection();

            // organization sub-section
            startSection(getI18nString("organization.title"));
            Organization organization = project.getOrganization();
            if (organization == null) {
                paragraph(getI18nString("noorganization"));
            } else {
                startTable();
                tableHeader(new String[] {getI18nString("field"), getI18nString("value")});
                tableRow(new String[] {getI18nString("organization.name"), organization.getName()});
                tableRowWithLink(new String[] {getI18nString("organization.url"), organization.getUrl()});
                endTable();
            }
            endSection();

            // build section
            startSection(getI18nString("build.title"));
            startTable();
            tableHeader(new String[] {getI18nString("field"), getI18nString("value")});
            tableRow(new String[] {getI18nString("build.groupid"), project.getGroupId()});
            tableRow(new String[] {getI18nString("build.artifactid"), project.getArtifactId()});
            tableRow(new String[] {getI18nString("build.version"), project.getVersion()});
            tableRow(new String[] {getI18nString("build.type"), project.getPackaging()});
            if (isJavaProject(project)) {
                tableRow(new String[] {getI18nString("build.javaVersion"), getMinimumJavaVersion()});
            }
            endTable();
            endSection();

            // download section
            DistributionManagement distributionManagement = project.getDistributionManagement();
            if (distributionManagement != null) {
                if (distributionManagement.getDownloadUrl() != null
                        && !distributionManagement.getDownloadUrl().isEmpty()) {
                    startSection(getI18nString("download"));
                    link(distributionManagement.getDownloadUrl(), distributionManagement.getDownloadUrl());
                    endSection();
                }
            }

            endSection();
        }

        private String getMinimumJavaVersion() {
            final Plugin compilerPlugin = BuildHelper.getCompilerPlugin(project);

            String forkFlag = BuildHelper.getPluginParameter(project, compilerPlugin, "fork", "maven.compiler.fork");
            if ("true".equalsIgnoreCase(forkFlag)) {
                // now deprecated
                // https://maven.apache.org/plugins/maven-compiler-plugin/compile-mojo.html#compilerVersion
                return BuildHelper.getPluginParameter(
                        project, compilerPlugin, "compilerVersion", "maven.compiler.compilerVersion");
            }
            return BuildHelper.discoverJavaRelease(project);
        }

        private void tableRowWithLink(String[] content) {
            sink.tableRow();

            for (int ctr = 0; ctr < content.length; ctr++) {
                String cell = content[ctr];

                sink.tableCell();

                if (cell == null || cell.isEmpty()) {
                    sink.text("-");
                } else if (ctr == content.length - 1) {
                    sink.link(cell);
                    sink.text(cell);
                    sink.link_();
                } else {
                    sink.text(cell);
                }
                sink.tableCell_();
            }

            sink.tableRow_();
        }

        /**
         * @param project not null
         * @return return <code>true</code> if the Maven project sounds like a Java Project, i.e. has a java type
         *         packaging (like jar, war...) or java files in the source directory, <code>false</code> otherwise.
         * @since 2.3
         */
        private boolean isJavaProject(MavenProject project) {
            String packaging = project.getPackaging().trim().toLowerCase(Locale.ENGLISH);
            if (packaging.equals("pom")) {
                return false;
            }

            // some commons java packaging
            if (packaging.equals("jar")
                    || packaging.equals("ear")
                    || packaging.equals("war")
                    || packaging.equals("rar")
                    || packaging.equals("sar")
                    || packaging.equals("har")
                    || packaging.equals("par")
                    || packaging.equals("ejb")) {
                return true;
            }

            // java files in the source directory?
            final File sourceDir = new File(project.getBuild().getSourceDirectory());
            if (sourceDir.exists()) {
                try {
                    if (!FileUtils.getFileNames(sourceDir, "**/*.java", null, false)
                            .isEmpty()) {
                        return true;
                    }
                } catch (IOException e) {
                    // ignored
                }
            }

            // maven-compiler-plugin ?
            Xpp3Dom pluginConfig =
                    project.getGoalConfiguration("org.apache.maven.plugins", "maven-compiler-plugin", null, null);
            return pluginConfig != null;
        }
    }
}
